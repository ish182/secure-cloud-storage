package com.example.cloudstorage.storage;

import com.amazonaws.services.s3.AmazonS3;
import com.example.cloudstorage.model.User;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import com.example.cloudstorage.entity.FileEntity;

public interface StorageService {

    // Upload new file (creates version 1)
    String uploadFile(MultipartFile file, User user);

    // Get files user can access
    List<FileEntity> getAccessibleFiles(User user);

    // Chunk merging (already exists)
    String mergeChunks(String fileName, int totalChunks, User user);


    String updateFile(MultipartFile file, FileEntity existingFile, User user);
}