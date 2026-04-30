package com.example.cloudstorage.controller;

import com.example.cloudstorage.entity.FileEntity;
import com.example.cloudstorage.model.User;
import com.example.cloudstorage.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import com.example.cloudstorage.storage.StorageService;
import com.example.cloudstorage.repository.FileRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.S3Object;
import com.amazonaws.services.s3.model.S3ObjectInputStream;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectRequest;
import com.amazonaws.services.s3.AmazonS3;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import java.util.List;

import com.example.cloudstorage.entity.FilePermission;
import com.example.cloudstorage.model.Permission;
import com.example.cloudstorage.repository.FilePermissionRepository;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;


@RestController
@RequestMapping("/files")
public class FileController {

    @Autowired
    private FilePermissionRepository filePermissionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StorageService storageService;

    @Autowired
    private FileRepository fileRepository;
    @Autowired
    private AmazonS3 amazonS3;
    @Value("${aws.bucketName}")
    private String bucketName;


    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public String uploadFile(@RequestParam("file") MultipartFile file) {
        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (file == null || file.isEmpty()) {
            return "File is missing!";
        }

        return storageService.uploadFile(file, user);
    }
    @GetMapping
    public List<FileEntity> getAllFiles() {

        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<FileEntity> allFiles = fileRepository.findAll();

        return allFiles.stream()
                .filter(file -> {
                    boolean isOwner = file.getUser().equals(user);

                    boolean hasAccess = filePermissionRepository
                            .findByFile_IdAndUser_Id(file.getId(), user.getId())
                            .map(fp -> {
                                Set<Permission> perms = fp.getPermissions();
                                return perms.contains(Permission.READ)
                                        || perms.contains(Permission.DOWNLOAD)
                                        || perms.contains(Permission.UPLOAD);
                            })
                            .orElse(false);

                    return isOwner || hasAccess;
                })
                .toList();

    }
    @GetMapping("/view/{fileName}")
    public ResponseEntity<byte[]> viewFile(@PathVariable String fileName) {

        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        FileEntity file = fileRepository.findAll().stream()
                .filter(f -> f.getFileName().equals(fileName))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("File not found"));

        boolean isOwner = file.getUser().equals(user);

        boolean hasReadPermission = filePermissionRepository
                .findByFileAndUser(file, user)
                .map(fp -> fp.getPermissions().contains(Permission.READ))
                .orElse(false);

        if (!isOwner && !hasReadPermission) {
            throw new RuntimeException("Access denied");
        }

        try {
            S3Object s3Object = amazonS3.getObject(bucketName, fileName);
            S3ObjectInputStream inputStream = s3Object.getObjectContent();

            byte[] content = inputStream.readAllBytes();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, "application/octet-stream")
                    .body(content);

        } catch (Exception e) {
            throw new RuntimeException("Error opening file");
        }
    }
    @GetMapping("/download/{fileName}")
    public ResponseEntity<byte[]> downloadFile(@PathVariable String fileName) {

        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        FileEntity file = fileRepository.findAll().stream()
                .filter(f -> f.getFileName().equals(fileName))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("File not found"));

        boolean isOwner = file.getUser().equals(user);

        boolean hasDownloadPermission = filePermissionRepository
                .findByFileAndUser(file, user)
                .map(fp -> fp.getPermissions().contains(Permission.DOWNLOAD))
                .orElse(false);

        if (!isOwner && !hasDownloadPermission) {
            throw new RuntimeException("Access denied");
        }

        try {
            S3Object s3Object = amazonS3.getObject(bucketName, fileName);
            S3ObjectInputStream inputStream = s3Object.getObjectContent();

            byte[] content = inputStream.readAllBytes();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + fileName + "\"")
                    .header(HttpHeaders.CONTENT_TYPE, "application/octet-stream")
                    .body(content);

        } catch (Exception e) {
            throw new RuntimeException("Error downloading file: " + e.getMessage());
        }
    }
    @PostMapping("/share")
    public String shareFile(
            @RequestParam String fileName,
            @RequestParam String email,
            @RequestParam Set<Permission> permissions
    ) {

        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        User targetUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Target user not found"));

        FileEntity file = fileRepository
                .findByFileNameAndUser(fileName, user)
                .orElseThrow(() -> new RuntimeException("File not found or not owner"));

        FilePermission filePermission = filePermissionRepository
                .findByFileAndUser(file, targetUser)
                .orElse(new FilePermission());

        filePermission.setFile(file);
        filePermission.setUser(targetUser);
        filePermission.setPermissions(permissions);
        System.out.println("Permissions received: " + permissions);

        filePermissionRepository.save(filePermission);

        return "File shared successfully!";
    }

    @PostMapping("/generate-link")
    public String generatePublicLink(@RequestParam String fileName) {

        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        FileEntity file = fileRepository
                .findByFileNameAndUser(fileName, user)
                .orElseThrow(() -> new RuntimeException("File not found"));

        String link = java.util.UUID.randomUUID().toString();
        file.setPublicLink(link);
        fileRepository.save(file);

        return "Public Link: " + "/files/public/" + link;
    }

    @GetMapping("/public/{link}")
    public ResponseEntity<byte[]> downloadPublicFile(@PathVariable String link) {

        FileEntity file = fileRepository.findByPublicLink(link)
                .orElseThrow(() -> new RuntimeException("Invalid link"));

        try {
            S3Object s3Object = amazonS3.getObject(bucketName, file.getFileName());
            S3ObjectInputStream inputStream = s3Object.getObjectContent();

            byte[] content = inputStream.readAllBytes();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + file.getFileName() + "\"")
                    .body(content);

        } catch (Exception e) {
            throw new RuntimeException("Error downloading file");
        }
    }

    @PostMapping("/unshare")
    public String unshareFile(@RequestParam String fileName,
                              @RequestParam String email) {

        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        User targetUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        FileEntity file = fileRepository
                .findByFileNameAndUser(fileName, user)
                .orElseThrow(() -> new RuntimeException("File not found or not owner"));

        FilePermission filePermission = filePermissionRepository
                .findByFileAndUser(file, targetUser)
                .orElseThrow(() -> new RuntimeException("User does not have access"));

        filePermissionRepository.delete(filePermission);

        return "Access removed successfully!";
    }

    @DeleteMapping("/delete/{fileId}")
    @Transactional
    public String deleteFile(@PathVariable Long fileId) {

        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        FileEntity file = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));

        try {
            filePermissionRepository.deleteByFile(file);
            amazonS3.deleteObject(bucketName, file.getFileName());
            fileRepository.delete(file);

            return "File deleted successfully!";

        } catch (Exception e) {
            throw new RuntimeException("Error deleting file: " + e.getMessage());
        }
    }
    @PostMapping("/upload-chunk")
    public String uploadChunk(
            @RequestParam("file") MultipartFile chunk,
            @RequestParam("fileName") String fileName,
            @RequestParam("chunkIndex") int chunkIndex,
            @RequestParam("totalChunks") int totalChunks) {

        User currentUser = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        try {
            String tempDir = "storage/temp/" + fileName;
            java.nio.file.Path chunkPath = java.nio.file.Paths
                    .get(tempDir, String.valueOf(chunkIndex));

            java.nio.file.Files.createDirectories(chunkPath.getParent());

            java.nio.file.Files.write(chunkPath, chunk.getBytes());

            if (chunkIndex == totalChunks - 1) {
                return storageService.mergeChunks(fileName, totalChunks, user);
            }

            return "Chunk uploaded";

        } catch (Exception e) {
            throw new RuntimeException("Chunk upload failed");
        }
    }
    @PutMapping("/update/{fileId}")
    public String updateFile(
            @PathVariable Long fileId,
            @RequestParam MultipartFile file
    ) {

        User currentUser = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        FileEntity fileEntity = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));

        boolean isOwner = fileEntity.getUser().equals(user);

        boolean hasUpdatePermission = filePermissionRepository
                .findByFileAndUser(fileEntity, user)
                .map(fp -> fp.getPermissions().contains(Permission.UPDATE))
                .orElse(false);

        if (!isOwner && !hasUpdatePermission) {
            throw new RuntimeException("Access denied: No update permission");
        }

        return storageService.updateFile(file, fileEntity, user);
    }
}
