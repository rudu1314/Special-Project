
package com.example.ABC.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

    // 依照 Email 查詢使用者
    Optional<User> findByEmail(String email);
}
