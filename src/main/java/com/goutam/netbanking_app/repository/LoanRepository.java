package com.goutam.netbanking_app.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.goutam.netbanking_app.Loan;

  

public interface LoanRepository extends JpaRepository<Loan, Long> {
    List<Loan> findByAccountNumberAndStatus(String accountNumber, String status);
    List<Loan> findByStatus(String status); // Ye naya line add karo
}