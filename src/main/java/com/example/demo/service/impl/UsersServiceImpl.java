package com.example.demo.service.impl;

import com.example.demo.entity.Users;
import com.example.demo.model.LoginDTO;
import com.example.demo.model.UserDTO;
import com.example.demo.repository.UsersRepository;
import com.example.demo.service.UsersService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class UsersServiceImpl implements UsersService {

    @Autowired
    private UsersRepository usersRepository;

    @Override
    public Users login(LoginDTO loginDTO) {
        Users u = usersRepository.findByUsername(loginDTO.getUsername());
        if (u == null) return null;

        if (u.getPassword() == null || !u.getPassword().equals(loginDTO.getPassword())) {
            return null;
        }
        return u;
    }

    @Override
    public List<Users> getAllUsers() {
        return usersRepository.findAll();
    }

    @Override
    public Users addUser(UserDTO dto) {
        if (dto.getUsername() == null || dto.getUsername().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu username");
        }
        if (dto.getFullName() == null || dto.getFullName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu fullName");
        }
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu password");
        }

        Users u = new Users();
        u.setFullName(dto.getFullName());
        u.setEmail(dto.getEmail());
        u.setUsername(dto.getUsername());
        u.setPhone(dto.getPhone());
        u.setRoleFromString(dto.getRole());
        u.setPassword(dto.getPassword()); // tạo mới dùng password

        return usersRepository.save(u);
    }

    @Override
    public Users updateUser(UserDTO dto) {
        if (dto.getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu id để cập nhật");
        }

        Users u = usersRepository.findById(dto.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy user"));

        // update thông tin
        u.setFullName(dto.getFullName());
        u.setEmail(dto.getEmail());
        u.setUsername(dto.getUsername());
        u.setPhone(dto.getPhone());
        u.setRoleFromString(dto.getRole());

        // đổi mật khẩu nếu có newPassword
        if (dto.getNewPassword() != null && !dto.getNewPassword().isBlank()) {
            // bắt buộc nhập mật khẩu cũ để check
            if (dto.getPassword() == null || dto.getPassword().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mật khẩu cũ");
            }
            if (!dto.getPassword().equals(u.getPassword())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu cũ không đúng");
            }
            u.setPassword(dto.getNewPassword());
        }

        return usersRepository.save(u);
    }

    @Override
    public void deleteUser(Long id) {
        usersRepository.deleteById(id);
    }
}
