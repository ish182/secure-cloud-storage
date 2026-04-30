package com.example.cloudstorage.repository;

import com.example.cloudstorage.entity.FileEntity;
import com.example.cloudstorage.entity.FilePermission;
import com.example.cloudstorage.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FilePermissionRepository extends JpaRepository<FilePermission, Long> {

    List<FilePermission> findByUser(User user);
    List<FilePermission> findByFile(FileEntity file);
    List<FilePermission> findByFile_Id(Long fileId);

    Optional<FilePermission> findByFileAndUser(FileEntity file, User user);
    Optional<FilePermission> findByFile_IdAndUser_Id(Long fileId, Long userId);
    void deleteByFile(FileEntity file);

}