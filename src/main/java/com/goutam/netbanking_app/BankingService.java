package com.goutam.netbanking_app;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.goutam.netbanking_app.repository.FDRepository;
import com.goutam.netbanking_app.repository.LoanRepository;
import com.goutam.netbanking_app.repository.TransactionRepository;
import com.goutam.netbanking_app.repository.UserRepository;

import jakarta.transaction.Transactional;
@Service
public class BankingService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private FDRepository fdRepository;

    @Autowired
    private LoanRepository loanRepository; // loan repository inject

    
    @Transactional
    public String transferMoney(String senderAcc, String receiverAcc, Double amount) {
        User sender = userRepository.findByAccountNumber(senderAcc);
        User receiver = userRepository.findByAccountNumber(receiverAcc);

        if (receiver == null) return "Receiver account not found!";
        if (sender.getBalance() < amount) return "Insufficient Balance!";

        sender.setBalance(sender.getBalance() - amount);
        receiver.setBalance(receiver.getBalance() + amount);
        userRepository.save(sender);
        userRepository.save(receiver);

        Transaction tx = new Transaction();
        tx.setSenderAcc(senderAcc);
        tx.setReceiverAcc(receiverAcc);
        tx.setAmount(amount);
        tx.setTimestamp(LocalDateTime.now());
        tx.setStatus("SUCCESS");
        transactionRepository.save(tx);

        return "Success";
    }

   
    @Transactional
    public String bookFixedDeposit(String accNo, Double amount, Integer years) {
        User user = userRepository.findByAccountNumber(accNo);
        if (user.getBalance() < amount) return "Insufficient Balance!";

        user.setBalance(user.getBalance() - amount);
        userRepository.save(user);

        FixedDeposit fd = new FixedDeposit();
        fd.setAccountNumber(accNo);
        fd.setDepositAmount(amount);
        fd.setInterestRate(7.5);
        fd.setDurationYears(years);
        fd.setMaturityAmount(amount * Math.pow((1 + 7.5/100), years));
        fd.setBookingDate(LocalDate.now());
        fd.setStatus("ACTIVE");  

        fdRepository.save(fd);
        return "Success";
    }

    @Transactional
    public String breakFixedDeposit(Long fdId) {
        
        FixedDeposit fd = fdRepository.findById(fdId).orElseThrow(() -> new RuntimeException("FD not found"));
        
        if (!"ACTIVE".equals(fd.getStatus())) return "FD is already closed!";

        User user = userRepository.findByAccountNumber(fd.getAccountNumber());
        
       
        user.setBalance(user.getBalance() + fd.getDepositAmount());
        fd.setStatus("CLOSED"); 
        
        userRepository.save(user);
        fdRepository.save(fd);

       
        Transaction tx = new Transaction();
        tx.setSenderAcc("FD_REFUND");
        tx.setReceiverAcc(user.getAccountNumber());
        tx.setAmount(fd.getDepositAmount());
        tx.setTimestamp(LocalDateTime.now());
        tx.setStatus("SUCCESS");
        transactionRepository.save(tx);

        return "Success";
    }
   
    public double calculateEMI(double p, double r, int n) {
        r = r / (12 * 100); // monthly interest rate
        n = n * 12; // monthly duration in months
        return (p * r * Math.pow(1 + r, n)) / (Math.pow(1 + r, n) - 1);
    }

 // --- BankingService.java ---

    @Transactional
    public String applyLoan(String accNo, String type, Double amount, Integer years, 
                            String idProof, String addProof, String incProof, String extraInfo) {
        
        User user = userRepository.findByAccountNumber(accNo);
        if (user == null) return "User record not found!";

        double rate = switch (type.toUpperCase()) {
            case "HOME" -> 8.5;
            case "EDUCATION" -> 7.0;
            case "GOLD" -> 10.0;
            default -> 12.0;
        };

        double emi = calculateEMI(amount, rate, years);
        double totalPayable = emi * years * 12;

        Loan loan = new Loan();
        loan.setAccountNumber(accNo);
        loan.setLoanType(type);
        loan.setPrincipalAmount(amount);
        loan.setInterestRate(rate);
        loan.setTenureYears(years);
        loan.setEmiAmount(Math.round(emi * 100.0) / 100.0);
        loan.setRemainingBalance(Math.round(totalPayable * 100.0) / 100.0);
        
        // CRITICAL CHANGE: Status 'PENDING'
        loan.setStatus("PENDING"); 
        loan.setStartDate(LocalDate.now());
        
        loan.setIdentityProof(idProof);
        loan.setAddressProof(addProof);
        loan.setIncomeProof(incProof);
        loan.setLoanDetails(extraInfo);

        loanRepository.save(loan);
       
        return "Success";
    }

    @Transactional
    public String processLoan(Long loanId, String decision) {
        Loan loan = loanRepository.findById(loanId).orElseThrow(() -> new RuntimeException("Loan not found"));
        
        if (!"PENDING".equals(loan.getStatus())) return "Already Processed";

        if ("APPROVE".equals(decision)) {
            loan.setStatus("ACTIVE");
            
            
            User user = userRepository.findByAccountNumber(loan.getAccountNumber());
            user.setBalance(user.getBalance() + loan.getPrincipalAmount());
            userRepository.save(user);

            // Transaction Entry
            Transaction tx = new Transaction();
            tx.setSenderAcc("LOAN_DISBURSEMENT");
            tx.setReceiverAcc(user.getAccountNumber());
            tx.setAmount(loan.getPrincipalAmount());
            tx.setTimestamp(LocalDateTime.now());
            tx.setStatus("SUCCESS");
            transactionRepository.save(tx);
            
            loanRepository.save(loan);
            return "Loan Approved Successfully";
        } else {
            loan.setStatus("REJECTED");
            loanRepository.save(loan);
            return "Loan Rejected";
        }
    }
    @Transactional
    public String payLoanEMI(Long loanId) {
        Loan loan = loanRepository.findById(loanId).orElseThrow(() -> new RuntimeException("Loan not found"));
        
        if (!"ACTIVE".equals(loan.getStatus())) return "Loan is already closed!";

        User user = userRepository.findByAccountNumber(loan.getAccountNumber());
        Double emi = loan.getEmiAmount();

        if (user.getBalance() < emi) return "Insufficient balance to pay EMI!";

      
        user.setBalance(user.getBalance() - emi);
        loan.setRemainingBalance(loan.getRemainingBalance() - emi);

       
        if (loan.getRemainingBalance() <= 0) {
            loan.setRemainingBalance(0.0);
            loan.setStatus("CLOSED");
        }

        userRepository.save(user);
        loanRepository.save(loan);

        // Transaction History
        Transaction tx = new Transaction();
        tx.setSenderAcc(user.getAccountNumber());
        tx.setReceiverAcc("LOAN_REPAYMENT");
        tx.setAmount(emi);
        tx.setTimestamp(LocalDateTime.now());
        tx.setStatus("EMI_PAID");
        transactionRepository.save(tx);

        return "Success";
    }
    
    public String generateDebitCard(String accNo, String cardType) {
        User user = userRepository.findByAccountNumber(accNo);
        
        // Logic to generate random 16 digit number
        String cardNo = "" + (long)(Math.random() * 1000000000000000L);
        String cvv = "" + (int)(Math.random() * 900 + 100);
        String expiry = "12/31"; // Example expiry
        
        // Save to Database (Create DebitCard Entity & Repository first)
        // DebitCard card = new DebitCard(accNo, cardNo, user.getFirstName() + " " + user.getLastName(), expiry, cvv, cardType);
        // debitCardRepository.save(card);
        
        return "Success";
    }
    
 

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional
    public String updateAccountStatus(String accNo, String status) {
        User user = userRepository.findByAccountNumber(accNo);
        if (user != null) {
            user.setAccountStatus(status);
            userRepository.save(user);
            return "Success";
        }
        return "User not found";
    }

    @Transactional
    public String addMoneyByAdmin(String accNo, Double amount) {
        User user = userRepository.findByAccountNumber(accNo);
        if (user != null) {
            user.setBalance(user.getBalance() + amount);
            userRepository.save(user);
            
            // Transaction entry for audit
            Transaction tx = new Transaction();
            tx.setSenderAcc("ADMIN_CASH_DEPOSIT");
            tx.setReceiverAcc(accNo);
            tx.setAmount(amount);
            tx.setTimestamp(LocalDateTime.now());
            tx.setStatus("SUCCESS");
            transactionRepository.save(tx);
            
            return "Success";
        }
        return "User not found";
    }
    
}