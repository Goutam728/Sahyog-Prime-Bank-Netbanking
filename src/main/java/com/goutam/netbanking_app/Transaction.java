package com.goutam.netbanking_app;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "bank_transactions")
public class Transaction {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    private String senderAcc;
    private String receiverAcc;
    private Double amount;
    private LocalDateTime timestamp;
    private String status;

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSenderAcc() { return senderAcc; }
    public void setSenderAcc(String senderAcc) { this.senderAcc = senderAcc; }
    public String getReceiverAcc() { return receiverAcc; }
    public void setReceiverAcc(String receiverAcc) { this.receiverAcc = receiverAcc; }
    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}