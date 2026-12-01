package bank.account.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 계좌 및 거래내역 정보 전달 객체.
public class AccountDTO {
    private long accountId;
    private String accountNumber;
    private BigDecimal balance;
    private String accountType;
    private String status;
    private int pinFailCount;

    public AccountDTO() { }

    public AccountDTO(long accountId, String accountNumber, BigDecimal balance, String accountType, String status, int pinFailCount) {
        this.accountId = accountId;
        this.accountNumber = accountNumber;
        this.balance = balance;
        this.accountType = accountType;
        this.status = status;
        this.pinFailCount = pinFailCount;
    }

    public long getAccountId() {
        return accountId;
    }

    public void setAccountId(long accountId) {
        this.accountId = accountId;
    }

    public long accountId() {
        return accountId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String accountNumber() {
        return accountNumber;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public BigDecimal balance() {
        return balance;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public String accountType() {
        return accountType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String status() {
        return status;
    }

    public int getPinFailCount() {
        return pinFailCount;
    }

    public void setPinFailCount(int pinFailCount) {
        this.pinFailCount = pinFailCount;
    }

    public int pinFailCount() {
        return pinFailCount;
    }

    public static class TransactionDTO {
        private long transactionId;
        private long accountId;
        private String transactionType;
        private BigDecimal amount;
        private BigDecimal balanceAfter;
        private String description;
        private LocalDateTime transactionDate;

        public TransactionDTO() { }

        public TransactionDTO(long transactionId, long accountId, String transactionType, BigDecimal amount, BigDecimal balanceAfter, String description, LocalDateTime transactionDate) {
            this.transactionId = transactionId;
            this.accountId = accountId;
            this.transactionType = transactionType;
            this.amount = amount;
            this.balanceAfter = balanceAfter;
            this.description = description;
            this.transactionDate = transactionDate;
        }

        public long getTransactionId() {
            return transactionId;
        }

        public void setTransactionId(long transactionId) {
            this.transactionId = transactionId;
        }

        public long transactionId() {
            return transactionId;
        }

        public long getAccountId() {
            return accountId;
        }

        public void setAccountId(long accountId) {
            this.accountId = accountId;
        }

        public long accountId() {
            return accountId;
        }

        public String getTransactionType() {
            return transactionType;
        }

        public void setTransactionType(String transactionType) {
            this.transactionType = transactionType;
        }

        public String transactionType() {
            return transactionType;
        }

        public BigDecimal getAmount() {
            return amount;
        }

        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }

        public BigDecimal amount() {
            return amount;
        }

        public BigDecimal getBalanceAfter() {
            return balanceAfter;
        }

        public void setBalanceAfter(BigDecimal balanceAfter) {
            this.balanceAfter = balanceAfter;
        }

        public BigDecimal balanceAfter() {
            return balanceAfter;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String description() {
            return description;
        }

        public LocalDateTime getTransactionDate() {
            return transactionDate;
        }

        public void setTransactionDate(LocalDateTime transactionDate) {
            this.transactionDate = transactionDate;
        }

        public LocalDateTime transactionDate() {
            return transactionDate;
        }
    }
}
