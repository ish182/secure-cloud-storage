package com.example.cloudstorage.repository;

import com.example.cloudstorage.entity.FileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

import com.example.cloudstorage.model.User;


public interface FileRepository extends JpaRepository<FileEntity, Long> {
    Optional<FileEntity> findByFileNameAndUser(String fileName, User user);
    Optional<FileEntity> findByFileName(String fileName);
    List<FileEntity> findByUser(User user);
    Optional<FileEntity> findByPublicLink(String publicLink);
    List<FileEntity> findByOriginalFileName(String originalFileName);
}