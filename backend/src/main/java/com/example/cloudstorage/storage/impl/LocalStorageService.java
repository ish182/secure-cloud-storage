package com.example.cloudstorage.storage.impl;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectRequest;
import com.example.cloudstorage.model.User;
import com.example.cloudstorage.storage.StorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Autowired;

import com.example.cloudstorage.entity.FileEntity;
import com.example.cloudstorage.repository.FileRepository;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class LocalStorageService implements StorageService {

    @Autowired
    private FileRepository fileRepository;
    @Autowired
    private AmazonS3 amazonS3;
    @Value("${aws.bucketName}")
    private String bucketName;

    @Override
    public String uploadFile(MultipartFile file, User user) {

        try {

            String fileName = System.currentTimeMillis() + "_" + file.getOriginalFilename();

            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());

            amazonS3.putObject(
                    new PutObjectRequest(
                            bucketName,
                            fileName,
                            file.getInputStream(),
                            metadata
                    )
            );

            String fileUrl = amazonS3.getUrl(bucketName, fileName).toString();

            FileEntity fileEntity = new FileEntity();
            fileEntity.setFileName(fileName);
            fileEntity.setOriginalFileName(file.getOriginalFilename());
            fileEntity.setFilePath(fileUrl);
            fileEntity.setUploadTime(LocalDateTime.now());
            fileEntity.setVersion(1);
            fileEntity.setUser(user);

            fileRepository.save(fileEntity);

            return fileUrl;

        } catch (Exception e) {
            throw new RuntimeException("Upload failed", e);
        }
    }

    @Override
    public String updateFile(MultipartFile file, FileEntity existingFile, User user) {

        try {
            String originalFileName = existingFile.getOriginalFileName();

            int newVersion = existingFile.getVersion() + 1;

            String name = originalFileName.contains(".")
                    ? originalFileName.substring(0, originalFileName.lastIndexOf("."))
                    : originalFileName;

            String extension = originalFileName.contains(".")
                    ? originalFileName.substring(originalFileName.lastIndexOf("."))
                    : "";

            String newFileName = name + "_v" + newVersion + extension;

            // ☁️ Upload to S3
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());

            amazonS3.putObject(
                    bucketName,
                    newFileName,
                    file.getInputStream(),
                    metadata
            );

            String fileUrl = amazonS3.getUrl(bucketName, newFileName).toString();

            // (Optional but recommended) delete old version from S3
            amazonS3.deleteObject(bucketName, existingFile.getFileName());

            // Save new version in DB
            FileEntity newFile = new FileEntity();
            newFile.setFileName(newFileName);
            newFile.setOriginalFileName(originalFileName);
            newFile.setVersion(newVersion);
            newFile.setFilePath(fileUrl); // ✅ S3 URL
            newFile.setUploadTime(LocalDateTime.now());
            newFile.setUser(user);

            fileRepository.save(newFile);

            return "File updated successfully (v" + newVersion + ")";

        } catch (Exception e) {
            throw new RuntimeException("Update failed: " + e.getMessage());
        }
    }

    @Override
    public String mergeChunks(String fileName, int totalChunks, User user) {

        try {
            String tempDir = "storage/temp/" + fileName;

            File mergedFile = new File("storage/merged/" + fileName);
            mergedFile.getParentFile().mkdirs();

            try (FileOutputStream fos = new FileOutputStream(mergedFile)) {

                for (int i = 0; i < totalChunks; i++) {

                    Path chunkPath = Paths.get(tempDir, String.valueOf(i));
                    Files.copy(chunkPath, fos);
                }
            }

            // ☁️ UPLOAD TO AWS S3
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(mergedFile.length());

            amazonS3.putObject(
                    new PutObjectRequest(
                            bucketName,
                            fileName,
                            new FileInputStream(mergedFile),
                            metadata
                    )
            );

            String fileUrl = amazonS3.getUrl(bucketName, fileName).toString();

            // 🗄️ SAVE IN DATABASE (IMPORTANT)
            FileEntity file = new FileEntity();
            file.setFileName(fileName);
            file.setOriginalFileName(fileName);
            file.setFilePath(fileUrl);   // 🔥 CHANGED: now S3 URL
            file.setUploadTime(LocalDateTime.now());
            file.setVersion(1);
            file.setUser(user);

            fileRepository.save(file);

            // 🧹 CLEAN TEMP FILES
            Files.walk(Paths.get(tempDir))
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try { Files.delete(path); } catch (Exception ignored) {}
                    });

            mergedFile.delete();

            return fileUrl;

        } catch (Exception e) {
            throw new RuntimeException("Merge + upload failed", e);
        }
    }

    @Override
    public List<FileEntity> getAccessibleFiles(User user) {
        return fileRepository.findByUser(user);
    }
}