package bank.member.dto;



//현호작성
// View에 쓸 로그인 DTO 
public class LoginUser {

	private final String memberId;
	private final String name;
	private final MemberRole role;         

	public LoginUser(String memberId, String name, MemberRole role) {
		this.memberId = memberId;
		this.name = name;
		this.role = role;
	}

	public String getMemberId() {
		return memberId;
	}

	public String getName() {
		return name;
	}

	public MemberRole getRole() {
		return role;
	}

	public boolean isAdmin() {
		return role == MemberRole.ADMIN;    
	}
}