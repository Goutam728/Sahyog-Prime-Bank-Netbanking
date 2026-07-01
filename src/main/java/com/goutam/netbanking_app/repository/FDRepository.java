package com.goutam.netbanking_app.repository;


import com.goutam.netbanking_app.FixedDeposit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FDRepository extends JpaRepository<FixedDeposit, Long> {
    List<FixedDeposit> findByAccountNumber(String accountNumber);
}