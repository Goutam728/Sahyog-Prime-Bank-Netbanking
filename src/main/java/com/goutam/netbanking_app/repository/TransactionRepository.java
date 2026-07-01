package com.goutam.netbanking_app.repository;
 
import com.goutam.netbanking_app.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    // Isse hum wahi transactions nikalenge jo us user se judi hain
    List<Transaction> findBySenderAccOrReceiverAccOrderByTimestampDesc(String sender, String receiver);
}