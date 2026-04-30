package com.example.cloudstorage.service;

import com.example.cloudstorage.model.User;

public interface UserService {
    User registerUser(User user);
    User loginUser(String username, String password);
}