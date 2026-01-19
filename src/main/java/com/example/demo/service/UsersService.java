package com.example.demo.service;

import com.example.demo.entity.Users;
import com.example.demo.model.LoginDTO;
import com.example.demo.model.UserDTO;

import java.util.List;

public interface UsersService {
    Users login(LoginDTO loginDTO);

    List<Users> getAllUsers();

    // ✅ tách rõ add / update cho dễ dùng
    Users addUser(UserDTO dto);

    Users updateUser(UserDTO dto);

    void deleteUser(Long id);
}
