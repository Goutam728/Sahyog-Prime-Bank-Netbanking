package com.goutam.netbanking_app.repository;

 
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.goutam.netbanking_app.User;

@Repository // Ye annotation zaroori hai
public interface UserRepository extends JpaRepository<User, Long> {
    User findByAccountNumber(String accountNumber);
}