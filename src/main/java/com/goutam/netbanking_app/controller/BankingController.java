package com.goutam.netbanking_app.controller;

import java.util.List; 

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.goutam.netbanking_app.BankingService;
import com.goutam.netbanking_app.FixedDeposit;
import com.goutam.netbanking_app.Loan;
import com.goutam.netbanking_app.Transaction;
import com.goutam.netbanking_app.User;
import com.goutam.netbanking_app.repository.FDRepository;
import com.goutam.netbanking_app.repository.LoanRepository;
import com.goutam.netbanking_app.repository.TransactionRepository;  
import com.goutam.netbanking_app.repository.UserRepository;

import jakarta.servlet.http.HttpSession;

@Controller
public class BankingController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BankingService bankingService;

    @Autowired
    private TransactionRepository transactionRepository;  

    @Autowired
    private FDRepository fdRepository;
    
    @Autowired
    private LoanRepository loanRepository;  
    
    @GetMapping("/")
    public String showLoginPage() {
        return "login"; 
    }
    
    @PostMapping("/dashboard")
    public String login(@RequestParam String accountNumber, @RequestParam String password, 
                        HttpSession session, Model model) {
        User user = userRepository.findByAccountNumber(accountNumber);

        if (user != null) {
            if ("Locked".equals(user.getAccountStatus())) {
                model.addAttribute("error", "Your account is LOCKED! Please contact Admin.");
                return "login";
            }

            if (user.getPassword().equals(password)) {
                user.setFailedAttempts(0);
                userRepository.save(user); 
                
 
                session.setAttribute("loggedInUser", user);
 
                if (user.getRole() != null && "ADMIN".equalsIgnoreCase(user.getRole())) {
                 
                    session.setAttribute("adminSession", "GK_ADMIN");
                    return "redirect:/admin_panel";
                }

                return "redirect:/main_dashboard";
            } else {
               
                int attempts = user.getFailedAttempts() + 1;
                user.setFailedAttempts(attempts);
                userRepository.save(user);
                model.addAttribute("error", "Invalid Credentials!");
                return "login";
            }
        } else {
            model.addAttribute("error", "Account not found!");
            return "login";
        }
    }
    @GetMapping("/transfer")
    public String showTransferPage(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");

        if (user == null) {
            return "redirect:/"; 
        }

        model.addAttribute("senderAcc", user.getAccountNumber());
        return "transfer";
    }

    @PostMapping("/perform_transfer")
    public String performTransfer(@RequestParam String senderAcc, 
                                  @RequestParam String receiverAcc, 
                                  @RequestParam Double amount, Model model) {
        
        String result = bankingService.transferMoney(senderAcc, receiverAcc, amount);
        
        if("Success".equals(result)) {
            User user = userRepository.findByAccountNumber(senderAcc);
            model.addAttribute("user", user);
            model.addAttribute("msg", "Transfer Successful!");
            
            // Transfer ke baad bhi updated history load karni hogi
            List<Transaction> history = transactionRepository.findBySenderAccOrReceiverAccOrderByTimestampDesc(senderAcc, senderAcc);
            model.addAttribute("transactions", history);
            
            return "dashboard";
        } else {
            model.addAttribute("senderAcc", senderAcc);
            model.addAttribute("error", result);
            return "transfer";
        }
    }
    
    @GetMapping("/statement")
    public String showStatement(@RequestParam(value = "accNo", required = false) String accNo, 
                                HttpSession session, Model model) {
        
        // 1. Session Check
        User loggedInUser = (User) session.getAttribute("loggedInUser");
        if (loggedInUser == null) {
            System.out.println("DEBUG: User session not found, redirecting to login.");
            return "redirect:/"; 
        }

        // 2. Account Number Handle (URL se ya Session se)
        String finalAccNo = (accNo != null && !accNo.isEmpty()) ? accNo : loggedInUser.getAccountNumber();
        System.out.println("DEBUG: Fetching statement for Account: " + finalAccNo);

        try {
            // 3. Data Fetching
            List<Transaction> history = transactionRepository.findBySenderAccOrReceiverAccOrderByTimestampDesc(finalAccNo, finalAccNo);
            
            model.addAttribute("transactions", history);
            model.addAttribute("currentAcc", finalAccNo);
            model.addAttribute("user", loggedInUser);
            
            System.out.println("DEBUG: Statement loaded successfully with " + history.size() + " transactions.");
            return "statement"; // CHECK: File ka naam 'statement.html' hi hona chahiye (Case Sensitive)
            
        } catch (Exception e) {
            System.out.println("DEBUG ERROR: " + e.getMessage());
            e.printStackTrace();
            return "error"; 
        }
    }
    // 2. Statement se wapas Dashboard par aane ke liye
    @GetMapping("/dashboard_back")
    public String backToDashboard(@RequestParam String accNo, Model model) {
        User user = userRepository.findByAccountNumber(accNo);
        model.addAttribute("user", user);
        return "dashboard";
    }
    
 // 1. For profile page showing
    @GetMapping("/profile")
    public String showProfile(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/"; 

       
        User freshUser = userRepository.findByAccountNumber(user.getAccountNumber());
        model.addAttribute("user", freshUser); 
        return "profile";
    }

    @GetMapping("/security")
    public String showSecurityPage(@RequestParam String accNo, HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/"; // Security check
        
        model.addAttribute("accNo", accNo);
        return "security"; // Ye wahi naam hona chahiye jo tumhari HTML file ka hai
    }

    // 3. Password Update karne ka asli logic
    @PostMapping("/update_password")
    public String updatePassword(@RequestParam String accNo, 
                                 @RequestParam String oldPass, 
                                 @RequestParam String newPass, Model model) {
        User user = userRepository.findByAccountNumber(accNo);
        
        if (user.getPassword().equals(oldPass)) {
            user.setPassword(newPass);
            userRepository.save(user);
            model.addAttribute("user", user);
            model.addAttribute("msg", "Password updated successfully!");
            return "dashboard"; // Success ke baad dashboard pe bhej do
        } else {
            model.addAttribute("accNo", accNo);
            model.addAttribute("error", "Current password is incorrect!");
            return "security"; // Galat password pe wapas security page
        }
    }
    
    @GetMapping("/main_dashboard")
    public String showDashboard(HttpSession session, Model model) {
        // Session se user uthaya
        User user = (User) session.getAttribute("loggedInUser");
        
        // Agar session expire ho gaya ya null hai
        if (user == null) {
            return "redirect:/"; 
        }
        
        // CRITICAL: Ye line dashboard ko bataati hai ki 'user' kya hai
        model.addAttribute("user", user); 
        
        return "dashboard";
    }
    
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate(); // Saara session data khatam
        return "redirect:/"; // Wapas login page par
    }
    
 // 1. Register Page dikhane ke liye
    @GetMapping("/register")
    public String showRegisterPage() {
        return "register";
    }

    @PostMapping("/register_user")
    public String registerUser(@RequestParam String firstName, 
                               @RequestParam String lastName,
                               @RequestParam String email,
                               @RequestParam String mobile,
                               @RequestParam String pan,
                               @RequestParam String aadhar,
                               @RequestParam String address,
                               @RequestParam String pincode,
                               @RequestParam String password, 
                               @RequestParam Double initialBalance, 
                               Model model) {
        try {
            User newUser = new User();
            // Ab hum 'name' ki jagah firstName aur lastName set karenge
            newUser.setFirstName(firstName);
            newUser.setLastName(lastName);
            
            newUser.setEmail(email);
            newUser.setMobile(mobile);
            newUser.setPan(pan.toUpperCase());
            newUser.setAadhar(aadhar);
            newUser.setAddress(address);
            newUser.setPincode(pincode);
            newUser.setPassword(password);
            newUser.setBalance(initialBalance);
            
            // Account Number Logic
            String newAccNo = String.valueOf((int)(Math.random() * 90000 + 10000));
            newUser.setAccountNumber(newAccNo);
            
            userRepository.save(newUser);
            
            model.addAttribute("msg", "Account Created! Your A/c No is: " + newAccNo);
            return "login"; 
            
        } catch (Exception e) {
            e.printStackTrace();
            model.addAttribute("error", "Error: " + e.getMessage());
            return "register";
        }
    }
    
    @GetMapping("/fd_calculator")
    public String showFDCalculator(@RequestParam(value = "accNo", required = false) String accNo, 
                                   HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/";
        
        // Agar URL mein accNo nahi hai, toh session wale user se le lo
        String finalAccNo = (accNo != null) ? accNo : user.getAccountNumber();
        
        model.addAttribute("accNo", finalAccNo);
        model.addAttribute("user", user); // Dashboard theme maintain karne ke liye user bhi bhej do
        return "fd-calculator";
    }
    
    @PostMapping("/book_fd")
    public String bookFD(@RequestParam String accNo, 
                         @RequestParam Double fdAmount, 
                         @RequestParam Integer fdYears, 
                         HttpSession session, Model model) {
        
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/";

        // --- NEW CONDITION START: Balance Check ---
        if (fdAmount > user.getBalance()) {
            model.addAttribute("error", "Insufficient Balance! Your current balance is ₹" + user.getBalance());
            model.addAttribute("accNo", accNo);
            model.addAttribute("user", user); // Balance dikhane ke liye user object bhi bhej do
            return "fd-calculator";
        }
        // --- NEW CONDITION END ---

        String result = bankingService.bookFixedDeposit(accNo, fdAmount, fdYears);

        if ("Success".equals(result)) {
            model.addAttribute("msg", "FD Booked Successfully!");
            
            // Database se fresh data nikaalo
            User updatedUser = userRepository.findByAccountNumber(accNo);
            session.setAttribute("loggedInUser", updatedUser);
            model.addAttribute("user", updatedUser);
            
            return "dashboard";
        } else {
            model.addAttribute("error", result);
            model.addAttribute("accNo", accNo);
            return "fd-calculator";
        }
    }
    
    @GetMapping("/admin/unlock")
    @ResponseBody // Sirf testing ke liye direct string return karega
    public String unlockUser(@RequestParam String accNo) {
        User user = userRepository.findByAccountNumber(accNo);
        if (user != null) {
            user.setFailedAttempts(0);
            user.setAccountStatus("Active");
            userRepository.save(user);
            return "Account " + accNo + " is now Unlocked!";
        }
        return "User not found!";
    }
    
    @GetMapping("/active_loans")
    public String showMyLoans(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/";

        // Data fetch karo
        List<Loan> activeLoansList = loanRepository.findByAccountNumberAndStatus(user.getAccountNumber(), "ACTIVE");
        
        // YAHAN DHAYAN DO: "loans" naam rakha hai taki tumhare th:if="${loans.empty}" se match ho
        model.addAttribute("loans", activeLoansList); 
        model.addAttribute("user", user);
        
        return "active-loans"; 
    }
    
    @PostMapping("/book_loan")
    public String bookLoan(@RequestParam String accNo, 
                           @RequestParam String type, 
                           @RequestParam Double amount, 
                           @RequestParam Integer years,
                           @RequestParam String idProof,
                           @RequestParam String addProof,
                           @RequestParam String incProof,
                           @RequestParam(required = false) String extraDetails, 
                           HttpSession session, Model model) {
        
        String result = bankingService.applyLoan(accNo, type, amount, years, idProof, addProof, incProof, extraDetails);
        
        if ("Success".equals(result)) {
            User updatedUser = userRepository.findByAccountNumber(accNo);
            session.setAttribute("loggedInUser", updatedUser);
            return "redirect:/main_dashboard"; 
        } else {
            User user = (User) session.getAttribute("loggedInUser");
            model.addAttribute("user", user);
            model.addAttribute("error", result);
            return "loan-gallery"; 
        }
    }
    @GetMapping("/loan_gallery")
    public String showLoanGallery(HttpSession session, Model model) {
        // Session se user nikalo
        User user = (User) session.getAttribute("loggedInUser");
        
        // Agar user login nahi hai, toh seedha login page pe bhej do
        if (user == null) {
            return "redirect:/"; 
        }

        // Sabse important line: Iske bina HTML pe data nahi dikhega
        model.addAttribute("user", user); 
        return "loan-gallery"; 
    }
    
    @GetMapping("/my_fds")
    public String showMyFDs(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/";
        
        List<FixedDeposit> myFds = fdRepository.findByAccountNumber(user.getAccountNumber());
        model.addAttribute("fds", myFds);
        model.addAttribute("user", user);
        return "my-fds"; // Is naam ki HTML file banani hogi
    }

    @PostMapping("/break_fd")
    public String breakFD(@RequestParam Long fdId, HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/";

        String result = bankingService.breakFixedDeposit(fdId);
        
        if ("Success".equals(result)) {
            User updatedUser = userRepository.findByAccountNumber(user.getAccountNumber());
            session.setAttribute("loggedInUser", updatedUser);
            model.addAttribute("msg", "FD Tod di gayi hai! Amount wapas credit ho gaya.");
            return "redirect:/main_dashboard";
        } else {
            model.addAttribute("error", result);
            return "redirect:/my_fds";
        }
    }
    
    @PostMapping("/pay_emi")
    public String payEMI(@RequestParam Long loanId, HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/";

        String result = bankingService.payLoanEMI(loanId);

        if ("Success".equals(result)) {
            User updatedUser = userRepository.findByAccountNumber(user.getAccountNumber());
            session.setAttribute("loggedInUser", updatedUser);
            model.addAttribute("msg", "EMI Paid Successfully!");
        } else {
            model.addAttribute("error", result);
        }
        return "redirect:/active_loans";
    }
    
    @GetMapping("/manage_cards")
    public String showManageCards(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/";

        model.addAttribute("user", user);
        // Yahan hum dummy data bhej rahe hain, baad mein DB se fetch karenge
        model.addAttribute("cardNumber", "4582 9901 2344 1234");
        return "manage-cards"; // Is naam ki HTML file banani hogi
    }
    
 // BankingController.java mein ye mappings add karo

    @GetMapping("/admin_login")
    public String showAdminLoginPage() {
        return "admin-login";
    }

    @PostMapping("/admin_dashboard")
    public String adminDashboard(@RequestParam String username, @RequestParam String password, HttpSession session, Model model) {
        // Hardcoded Admin for now (Professional approach: DB based)
        if ("admin123".equals(username) && "gk@admin".equals(password)) {
            session.setAttribute("adminSession", "GK_ADMIN");
            return "redirect:/admin_panel";
        }
        model.addAttribute("error", "Invalid Admin Credentials!");
        return "admin-login";
    }

    @GetMapping("/admin_panel")
    public String showAdminPanel(HttpSession session, Model model) {
        if (session.getAttribute("adminSession") == null) return "redirect:/admin_login";
        
        List<User> users = bankingService.getAllUsers();
        model.addAttribute("users", users);
        return "admin-panel";
    }

     
    
    @PostMapping("/admin/update_user")
    public String adminUserAction(@RequestParam String accNo, 
                                 @RequestParam String action, 
                                 @RequestParam(required = false) Double amount,
                                 HttpSession session) {
        // Security Check: Sirf Admin hi ye kar sake
        User loggedInUser = (User) session.getAttribute("loggedInUser");
        if (loggedInUser == null || !"ADMIN".equals(loggedInUser.getRole())) {
            return "redirect:/";
        }

        if ("BLOCK".equals(action)) {
            bankingService.updateAccountStatus(accNo, "Locked");
        } else if ("ACTIVATE".equals(action)) {
            bankingService.updateAccountStatus(accNo, "Active");
        } else if ("ADD_CASH".equals(action) && amount != null) {
            bankingService.addMoneyByAdmin(accNo, amount);
        }
        
        return "redirect:/admin_panel";
    }
    
 // --- BankingController.java ---

    @GetMapping("/admin/pending_loans")
    public String viewPendingLoans(HttpSession session, Model model) {
        if (session.getAttribute("adminSession") == null) return "redirect:/admin_login";
        
        // Repository mein naya method banana padega: findByStatus("PENDING")
        List<Loan> pendingLoans = loanRepository.findByStatus("PENDING");
        model.addAttribute("loans", pendingLoans);
        return "admin-loans";
    }

    @PostMapping("/admin/loan_action")
    public String handleLoanAction(@RequestParam Long loanId, @RequestParam String action) {
        bankingService.processLoan(loanId, action);
        return "redirect:/admin/pending_loans";
    }
    
}