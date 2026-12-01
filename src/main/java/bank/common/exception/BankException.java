package bank.common.exception;



//현호작성
public class BankException extends RuntimeException{
	
	public BankException(String message) {
		super(message);
	}
	
	public BankException(String message, Throwable cause) {
		super(message, cause);
	}


}
