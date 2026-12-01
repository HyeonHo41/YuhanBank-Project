package bank.maintenance.service;

// 현호작성
// 점검 상태 플래그 -> 점검 스케줄러가 5초마다 바꾸고, 필터·다른 스케줄러·화면은 읽기만 함
public final class MaintenanceState {

	// volatile : 한 스레드가 바꾼 값을 다른 스레드가 바로 보게 함
	private static volatile boolean active;   // 지금 점검 중인지
	private static volatile String banner;    // 화면 위쪽 안내 문구 (없으면 null)

	private MaintenanceState() {
	}

	// 지금 점검 중인지
	public static boolean isActive() {
		return active;
	}

	// 화면 안내 문구
	public static String getBanner() {
		return banner;
	}

	// 상태 변경 (MaintenanceService만 호출)
	static void update(boolean isActive, String text) {
		active = isActive;
		banner = text;
	}
}
