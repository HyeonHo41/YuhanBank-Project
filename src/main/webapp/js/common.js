/* =====================================================================
   현호작성
   모든 화면 공통 동작 (footer.jspf 에서 불러옴)
   1. 자동 로그아웃 카운트다운 + 안 읽은 알림 수   2. OTP 받기
   ===================================================================== */
(function () {
	"use strict";

	var ctx = document.body.getAttribute("data-ctx") || "";

	/* ---------- 1. 자동 로그아웃 카운트다운 ---------- */
	var timer = document.getElementById("logout-timer");

	if (timer) {
		var left = parseInt(timer.getAttribute("data-seconds"), 10);
		var warning = parseInt(timer.getAttribute("data-warning"), 10);
		var leftText = timer.querySelector(".logout-left");
		var extendBtn = document.getElementById("logout-extend");
		var bellCount = document.getElementById("bell-count");

		// 남은 시간 표시 (60초 남으면 빨간색 + 연장 버튼)
		var show = function () {
			var m = Math.floor(left / 60);
			var s = left % 60;
			leftText.textContent = m + ":" + (s < 10 ? "0" : "") + s;
			var warn = left <= warning;
			timer.classList.toggle("warn", warn);
			extendBtn.hidden = !warn;
		};

		// 서버가 알려 준 값으로 맞춤 {"seconds":540,"warning":60,"unread":3}
		var apply = function (data) {
			left = data.seconds;
			if (bellCount && typeof data.unread === "number") {
				bellCount.textContent = data.unread;
				bellCount.hidden = data.unread === 0;
			}
			show();
		};

		// 서버에 남은 시간 묻기 (401 = 이미 로그아웃됨 -> /main 으로 가면 로그인 화면으로 보내 줌)
		var sync = function (method, url) {
			return fetch(ctx + url, { method: method })
				.then(function (r) {
					if (r.status === 401) {
						location.href = ctx + "/main";
						return null;
					}
					return r.json();
				})
				.then(function (data) {
					if (data) apply(data);
				})
				.catch(function () { /* 네트워크 오류는 다음 확인 때 다시 */ });
		};

		// 1초마다 줄이기 -> 0이 되면 다른 탭에서 활동했을 수 있어서 서버에 한 번 더 확인
		setInterval(function () {
			if (left > 0) {
				left--;
				show();
				if (left === 0) sync("GET", "/session/remaining").then(function () {
					if (left === 0) location.href = ctx + "/main";
				});
			}
		}, 1000);

		// 30초마다 서버와 맞춤 (안 읽은 알림 수도 같이 갱신)
		setInterval(function () { sync("GET", "/session/remaining"); }, 30000);

		// 연장 버튼 -> 활동 시각 갱신
		extendBtn.addEventListener("click", function () { sync("POST", "/session/extend"); });

		show();
	}

	/* ---------- 2. OTP 받기 ----------
	   사용법 : <button type="button" data-otp-purpose="TRANSFER" data-otp-target="otp-msg">인증번호 받기</button>
	            <p id="otp-msg" aria-live="polite"></p>
	   알림함이 따로 있지만 시연용으로 화면에도 번호와 남은 시간을 보여 준다 */
	var otpTimers = {};

	document.querySelectorAll("[data-otp-purpose]").forEach(function (btn) {
		btn.addEventListener("click", function () {
			var targetId = btn.getAttribute("data-otp-target");
			var out = document.getElementById(targetId);

			fetch(ctx + "/otp/issue", {
				method: "POST",
				headers: { "Content-Type": "application/x-www-form-urlencoded" },
				body: "purpose=" + encodeURIComponent(btn.getAttribute("data-otp-purpose"))
			})
				.then(function (r) { return r.json(); })
				.then(function (data) {
					if (data.error) {
						out.textContent = data.error;
						return;
					}
					// 다시 받으면 이전 카운트다운은 멈춤
					clearInterval(otpTimers[targetId]);
					var sec = data.seconds;
					var render = function () {
						out.textContent = sec > 0
							? "인증번호 " + data.code + " (" + sec + "초 안에 입력, 알림함에도 보냈어요)"
							: "인증번호가 만료되었습니다. 다시 받아주세요.";
					};
					render();
					otpTimers[targetId] = setInterval(function () {
						sec--;
						render();
						if (sec <= 0) clearInterval(otpTimers[targetId]);
					}, 1000);
				})
				.catch(function () { out.textContent = "인증번호를 받지 못했습니다. 잠시 후 다시 시도해주세요."; });
		});
	});
})();
