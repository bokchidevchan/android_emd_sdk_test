# EDM 시스템 Q&A

## 목차
1. [모듈 구조](#1-모듈-구조)
2. [Agent와 SDK의 차이](#2-agent와-sdk의-차이)
3. [AIDL과 Binder](#3-aidl과-binder)
4. [앱 간 통신 보안](#4-앱-간-통신-보안)
5. [배포 구조](#5-배포-구조)

---

## 1. 모듈 구조

### Q: agent, sdk, app, shared가 뭐야?

```
AndroidEMDSDKTest/
│
├── shared/     ← 공통 인터페이스 (AIDL)
│                  "이런 기능들을 제공합니다" 계약서
│
├── agent/      ← 독립 앱 (APK)
│                  Device Owner 권한으로 실제 기기 제어
│
├── sdk/        ← 라이브러리 (AAR)
│                  Agent와 쉽게 통신하는 도구
│
└── app/        ← 데모 앱
                   SDK 사용 방법 예시 (배포 안 함)
```

### Q: 고객사 키오스크에 깔리는 앱은 뭐야?

**2개 앱이 설치됩니다:**

```
키오스크 기기
│
├── 📦 앱 1: EDM Agent (우리가 제공한 APK)
│      └── Device Owner 권한
│      └── 백그라운드 실행
│      └── 기기 제어 담당
│
└── 📦 앱 2: 고객사 앱 (고객이 개발)
       └── SDK + Shared AAR 포함
       └── 실제 사용자가 보는 화면
```

---

## 2. Agent와 SDK의 차이

### Q: Agent는 뭐하는 거야? 그냥 멀티모듈로 된 SDK라고 생각하면 돼?

**아니요! Agent는 SDK가 아니라 별도의 독립 앱입니다.**

```
sdk = 라이브러리 (AAR 파일)
      └── 다른 앱에 "포함"되어 배포
      └── 단독 실행 불가

agent = 독립 앱 (APK 파일)
      └── 단독으로 설치됨
      └── 별도 프로세스로 실행
      └── Device Owner 권한 보유
```

### Q: 왜 Agent가 필요한가?

**Device Owner 권한은 기기당 딱 1개 앱만 가질 수 있기 때문!**

```
만약 SDK에 Device Owner 기능을 넣으면?

고객사 A 앱 (SDK 포함) → Device Owner
고객사 B 앱 (SDK 포함) → ❌ Device Owner 불가!

→ 한 기기에 여러 앱이 SDK를 쓸 수 없음!

그래서 분리:

Agent 앱 → Device Owner (딱 1개)
    ▲
    │ AIDL 통신
    ▼
고객사 A 앱 (SDK 포함) → Agent에게 "요청"
고객사 B 앱 (SDK 포함) → Agent에게 "요청"

→ 여러 앱이 동시에 기기 제어 가능!
```

### Q: 비유로 설명하면?

```
Agent = IT 관리자 (1명)
        └── 서버실 열쇠 보유 (Device Owner)
        └── 시스템 권한 있음

SDK = 내선 전화
        └── IT 관리자에게 요청하는 도구

고객사 앱 = 직원들
        └── 내선 전화(SDK)로 IT 관리자(Agent)에게 요청
        └── "컴퓨터 잠금해주세요"
        └── "프로그램 설치해주세요"
```

---

## 3. AIDL과 Binder

### Q: AIDL이 뭐야? 그냥 캡슐화 아니야?

**아니요! 캡슐화와 AIDL은 근본적으로 다릅니다.**

```
캡슐화 (같은 프로세스, 같은 메모리)
─────────────────────────────────────
하나의 앱 안에서:

class A {                    class B {
    fun call() {                 private val x = 10
        b.doSomething()  ───►    fun doSomething()
    }                        }
}

→ 그냥 메모리 주소로 직접 접근!


AIDL (다른 프로세스, 다른 메모리)
─────────────────────────────────────
앱 A (프로세스 1234)         앱 B (프로세스 5678)
메모리: 0x1000~0x2000        메모리: 0x5000~0x6000

b.doSomething()    ❌ 직접 접근 불가!
       │
       ▼
  🚫 Crash!        OS가 보안상 막아버림!

→ 완전히 분리된 메모리!
→ 그래서 AIDL이 필요
```

### Q: 커널 통신하는 부분이 어디야?

**우리 코드에서는 안 보입니다. Android가 자동 생성한 코드 안에 숨어있습니다.**

```kotlin
// 우리가 작성한 코드
service.lockDevice()  // ← 그냥 메서드 호출처럼 보임

// Android가 AIDL에서 자동 생성한 코드 (IEDMInterface.java)
public static class Proxy implements IEDMInterface {
    private android.os.IBinder mRemote;

    @Override
    public boolean lockDevice() throws RemoteException {
        Parcel _data = Parcel.obtain();
        Parcel _reply = Parcel.obtain();

        // ⭐ 여기서 커널로 전송!
        mRemote.transact(TRANSACTION_lockDevice, _data, _reply, 0);
        //       ↑ 이 한 줄이 커널 Binder 드라이버 호출

        return _reply.readInt() != 0;
    }
}
```

### Q: Binder와 Agent 통제 로직은 어디를 봐야 해?

**EDMService.kt 하나만 보면 됩니다!**

```kotlin
// agent/src/main/java/.../service/EDMService.kt

// 1. Binder 구현 (68줄)
private val binder = object : IEDMInterface.Stub() {
    override fun lockDevice(): Boolean {
        verifyCallerPermission()  // 권한 체크
        return devicePolicyController.lockDevice()
    }
}

// 2. 권한 검증 (231줄)
private fun verifyCallerPermission() {
    val callingUid = Binder.getCallingUid()  // ← 커널이 알려주는 호출자 UID

    if (callingUid == Process.myUid()) return  // 같은 앱이면 OK

    val result = checkCallingPermission("...BIND_EDM_SERVICE")
    if (result != PERMISSION_GRANTED) {
        throw SecurityException("Permission denied")
    }
}

// 3. 서비스 바인딩 (437줄)
override fun onBind(intent: Intent?): IBinder {
    return binder  // SDK가 연결하면 이 binder 반환
}
```

---

## 4. 앱 간 통신 보안

### Q: 왜 Binder가 토큰 인증보다 나아?

**성능 때문입니다!**

```
토큰 인증:
─────────
1. 토큰 문자열 파싱
2. DB/메모리에서 토큰 조회
3. 만료 시간 확인
4. 권한 조회
→ 매 호출마다 반복!
→ 응답 시간: 10~100ms

Binder:
───────
1. 커널이 "이 호출은 UID 10234에서 왔음" 자동 전달
2. UID는 앱 설치 시 OS가 부여 (위조 불가!)
→ 추가 검증 필요 없음!
→ 응답 시간: 0.1ms (100배 빠름!)
```

### Q: Agent는 위조가 안 돼? 고객사로 보내면 위조되는 거 아니야?

**맞습니다! Agent APK를 디컴파일해서 수정하면 위조 가능합니다.**

```
Agent 위조 시도:
1. 해커가 Agent APK 다운로드
2. 디컴파일 (jadx, apktool)
3. verifyCallerPermission() 삭제
4. 다시 빌드 & 자기 키로 서명

결과: 위조된 Agent 완성!
```

**그래서 서버 인증이 필요합니다:**

```
레이어 1: Binder UID (현재 구현)
→ SDK 위조 방지
→ Agent 위조에는 무력

레이어 2: 서버 인증 (추가 필요)
→ Agent 위조 방지
→ 등록된 기기만 허용

레이어 3: APK 무결성 검사 (추가 필요)
→ 런타임에 자기 서명 검증
→ SafetyNet / Play Integrity API
```

### Q: 설치되어 있는 Agent 앱을 참조하는 게 보안상 가능해?

**기본적으로 불가능하지만, AndroidManifest.xml에서 명시적으로 허용합니다.**

```xml
<!-- agent/AndroidManifest.xml -->

<!-- 커스텀 권한 정의 -->
<permission
    android:name="io.github.bokchidevchan.edm.permission.BIND_EDM_SERVICE"
    android:protectionLevel="signature" />
<!--                        ↑ 같은 서명 키로 빌드된 앱만! -->

<!-- 서비스에 권한 적용 -->
<service
    android:name=".service.EDMService"
    android:exported="true"    <!-- 다른 앱에서 접근 허용 -->
    android:permission="...BIND_EDM_SERVICE">  <!-- 단, 권한 필요 -->
```

**protectionLevel 종류:**

| 레벨 | 의미 |
|------|------|
| `normal` | 아무나 사용 가능 |
| `dangerous` | 사용자 승인 필요 |
| `signature` | **같은 서명 키로 빌드된 앱만** |

---

## 5. 배포 구조

### Q: 고객에게 Agent와 SDK 둘 다 AAR 파일로 전달해?

**아니요! 형태가 다릅니다.**

```
Agent = APK (앱)
        └── 기기에 "설치"하는 독립 앱
        └── edm-agent-v1.0.0.apk

SDK = AAR (라이브러리)
        └── 고객 앱에 "포함"하는 라이브러리
        └── edm-sdk-v1.0.0.aar
        └── edm-shared-v1.0.0.aar
```

### Q: 고객에게 전달하는 파일은?

```
고객사에 전달/
│
├── agent/
│   └── edm-agent-v1.0.0.apk        ← 기기에 설치
│
├── sdk/
│   ├── edm-sdk-v1.0.0.aar          ← 앱에 포함
│   └── edm-shared-v1.0.0.aar       ← 같이 필요
│
└── docs/
    ├── 설치가이드.pdf
    └── SDK연동가이드.pdf
```

### Q: 고객 키오스크에 고객사 앱, Agent APK 2개를 설치한다고 생각하면 돼?

**네, 정확합니다!**

```
키오스크 기기
│
├── 📦 앱 1: EDM Agent (우리가 제공)
│      └── Device Owner
│      └── 백그라운드 실행
│
└── 📦 앱 2: 고객사 앱 (고객이 개발, SDK 포함)
       └── 사용자가 보는 화면
```

### Q: 고객사 앱이랑 Agent가 어떻게 통신해?

**AIDL (Binder)로 통신합니다.**

```
고객사 앱                              EDM Agent
──────────                             ─────────

1. edmClient.connect()
      │
      ▼
   bindService() ────────────────────► EDMService 시작
      │                                     │
      │◄─────────────────────────────── onBind() → binder 반환
      │          IBinder
      ▼
   연결 완료!

2. edmClient.lockDevice()
      │
      ▼
   service.lockDevice() ─────────────► binder.lockDevice()
      │                 (AIDL IPC)          │
      │                                     ▼
      │                             verifyCallerPermission()
      │                                     │
      │                                     ▼
      │                             devicePolicyController
      │                                .lockDevice()
      │                                     │
      │◄─────────────────────────────── return true
      ▼
   성공!                                📱 화면 잠금
```

**고객사 앱 코드 예시:**

```kotlin
class KioskActivity : AppCompatActivity() {

    private lateinit var edmClient: EDMClient  // SDK 클래스

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. SDK 초기화
        edmClient = EDMClient.getInstance(this)

        // 2. Agent에 연결 (bindService)
        edmClient.connect()
    }

    fun onLockButtonClick() {
        // 3. Agent에게 요청 (AIDL 호출)
        edmClient.lockDevice()
    }
}
```

---

## 핵심 정리

```
┌─────────────────────────────────────────────────────────────────────┐
│                         전체 구조                                    │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│   우리가 제공          고객이 개발           키오스크 기기            │
│   ────────────        ────────────          ────────────            │
│                                                                      │
│   Agent APK ─────────────────────────────► 설치됨                   │
│       │                                       │                      │
│       │                                       │ AIDL                 │
│       │                                       │ 통신                 │
│   SDK AAR ──────► 고객사 앱에 포함 ────────► 설치됨                 │
│   Shared AAR ───►                                                   │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

| 모듈 | 빌드 결과 | 전달 | 설치 위치 |
|------|----------|------|----------|
| agent | APK | 파일 | 기기에 앱으로 |
| sdk | AAR | 파일 | 고객 앱에 포함 |
| shared | AAR | sdk와 함께 | 고객 앱에 포함 |
| app | - | 안 함 | - (샘플용) |
