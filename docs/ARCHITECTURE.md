# EDM 시스템 아키텍처 완전 가이드

## 목차
1. [개요](#1-개요)
2. [모듈 구조](#2-모듈-구조)
3. [AIDL이란?](#3-aidl이란)
4. [각 모듈 상세 설명](#4-각-모듈-상세-설명)
5. [데이터 흐름](#5-데이터-흐름)
6. [실제 코드로 보는 동작 원리](#6-실제-코드로-보는-동작-원리)
7. [시나리오별 흐름](#7-시나리오별-흐름)

---

## 1. 개요

### EDM이란?
**EDM (Enterprise Device Management)**은 기업에서 직원들의 Android 기기를 원격으로 관리하는 시스템입니다.

### 왜 4개의 모듈로 나눴을까?

```
문제: 하나의 앱으로 다 만들면 안 될까?

답: Android 보안 정책 때문에 안 됩니다!

┌─────────────────────────────────────────────────────────────────────┐
│                                                                      │
│   Device Owner 권한 = 기기당 딱 1개의 앱만 가질 수 있음!             │
│                                                                      │
│   그래서...                                                          │
│                                                                      │
│   • Agent 앱 → Device Owner 권한을 가진 "관리자 앱"                 │
│   • 다른 앱들 → Agent에게 "부탁"해서 기기 제어                       │
│                                                                      │
│   이 "부탁"을 쉽게 하려고 SDK를 만든 것!                            │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 2. 모듈 구조

```
AndroidEMDSDKTest/
│
├── shared/     ← 📜 계약서 (AIDL 인터페이스)
│                  "이런 기능들을 제공합니다"
│
├── agent/      ← 🤖 실행자 (Device Owner 앱)
│                  "실제로 기기를 제어합니다"
│
├── sdk/        ← 🔧 도구 (라이브러리)
│                  "Agent와 쉽게 통신하는 도구"
│
└── app/        ← 📱 예시 앱 (데모)
                   "SDK 사용 방법을 보여줍니다"
```

### 모듈 간 의존성

```
┌─────────────────────────────────────────────────────────────────────┐
│                       의존성 관계도                                   │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│                         ┌─────────┐                                 │
│                         │ shared  │                                 │
│                         │  (AIDL) │                                 │
│                         └────┬────┘                                 │
│                              │                                       │
│              ┌───────────────┼───────────────┐                      │
│              │               │               │                      │
│              ▼               ▼               ▼                      │
│         ┌─────────┐    ┌─────────┐    ┌─────────┐                  │
│         │  agent  │    │   sdk   │    │   app   │                  │
│         └─────────┘    └────┬────┘    └────┬────┘                  │
│                             │              │                        │
│                             │              │                        │
│                             └──────┬───────┘                        │
│                                    │                                │
│                                    ▼                                │
│                            app은 sdk를 사용                         │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

### build.gradle에서의 의존성

```kotlin
// agent/build.gradle.kts
dependencies {
    implementation(project(":shared"))  // AIDL 사용
}

// sdk/build.gradle.kts
dependencies {
    implementation(project(":shared"))  // AIDL 사용
}

// app/build.gradle.kts
dependencies {
    implementation(project(":shared"))  // AIDL 사용
    implementation(project(":sdk"))     // SDK 사용
}
```

---

## 3. AIDL이란?

### 문제: Android 앱들은 서로 격리되어 있음

```
┌─────────────────────────────────────────────────────────────────────┐
│                    Android 프로세스 격리                              │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│   ┌─────────────────┐         ┌─────────────────┐                   │
│   │   앱 A (SDK)     │         │   앱 B (Agent)  │                   │
│   │                 │   🚫    │                 │                   │
│   │  프로세스 1234   │ ─────── │  프로세스 5678   │                   │
│   │                 │ 직접 접근│                 │                   │
│   │  메모리 영역 A   │  불가!  │  메모리 영역 B   │                   │
│   └─────────────────┘         └─────────────────┘                   │
│                                                                      │
│   → 앱 A가 앱 B의 함수를 직접 호출할 수 없음!                        │
│   → 앱 A가 앱 B의 변수를 직접 읽을 수 없음!                          │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

### 해결: AIDL (Android Interface Definition Language)

```
┌─────────────────────────────────────────────────────────────────────┐
│                    AIDL을 통한 IPC (프로세스 간 통신)                  │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│   ┌─────────────────┐         ┌─────────────────┐                   │
│   │   앱 A (SDK)     │         │   앱 B (Agent)  │                   │
│   │                 │         │                 │                   │
│   │  IEDMInterface  │  AIDL   │  IEDMInterface  │                   │
│   │    (Proxy)      │ ──────► │    (Stub)       │                   │
│   │                 │   IPC   │                 │                   │
│   │  "잠금해줘!"     │         │  "OK, 잠금!"    │                   │
│   └─────────────────┘         └─────────────────┘                   │
│                                                                      │
│   AIDL이 자동으로:                                                   │
│   1. 데이터를 직렬화 (Parcel)                                        │
│   2. 다른 프로세스로 전송                                            │
│   3. 데이터를 역직렬화                                               │
│   4. 실제 함수 호출                                                  │
│   5. 결과를 다시 전송                                                │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

### AIDL 파일 예시

```java
// shared/src/main/aidl/.../IEDMInterface.aidl

interface IEDMInterface {
    // 이 인터페이스에 정의된 메서드들은
    // 다른 앱(프로세스)에서 호출할 수 있습니다!

    boolean lockDevice();
    SystemMetrics getSystemMetrics();
    boolean enableKioskMode(String packageName);
}
```

### AIDL 컴파일 후 생성되는 코드

```
┌─────────────────────────────────────────────────────────────────────┐
│            AIDL 빌드 시 자동 생성되는 클래스들                         │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│   IEDMInterface.aidl                                                │
│         │                                                            │
│         ▼ (Android 빌드 시스템이 자동 생성)                          │
│                                                                      │
│   IEDMInterface.java                                                │
│   ├── interface IEDMInterface                                       │
│   │                                                                  │
│   ├── abstract class Stub (서버 측 - Agent가 구현)                   │
│   │   └── 실제 로직을 구현하는 쪽                                    │
│   │                                                                  │
│   └── class Proxy (클라이언트 측 - SDK가 사용)                       │
│       └── 호출을 전달하는 쪽                                         │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 4. 각 모듈 상세 설명

### 4.1 shared 모듈 (공통 계약)

**목적**: Agent와 SDK가 같은 "언어"로 대화할 수 있게 합니다.

```
shared/
└── src/main/
    ├── aidl/                          # AIDL 인터페이스
    │   └── io/github/bokchidevchan/edm/shared/
    │       ├── IEDMInterface.aidl     # 메인 인터페이스
    │       ├── IEDMCallback.aidl      # 콜백 인터페이스
    │       └── model/
    │           ├── CommandRequest.aidl
    │           ├── CommandResult.aidl
    │           └── SystemMetrics.aidl
    │
    └── java/                          # Kotlin 데이터 클래스
        └── io/github/bokchidevchan/edm/shared/model/
            ├── CommandRequest.kt      # 명령 요청
            ├── CommandResult.kt       # 명령 결과
            ├── SystemMetrics.kt       # 시스템 정보
            └── SecurityPolicy.kt      # 보안 정책
```

#### IEDMInterface.aidl 상세

```java
interface IEDMInterface {

    // ═══════════════════════════════════════════════
    // 콜백 관리 (비동기 이벤트 수신)
    // ═══════════════════════════════════════════════
    void registerCallback(IEDMCallback callback);
    void unregisterCallback(IEDMCallback callback);

    // ═══════════════════════════════════════════════
    // 명령 실행
    // ═══════════════════════════════════════════════

    // 동기 실행: 결과 받을 때까지 대기
    CommandResult executeCommand(in CommandRequest request);

    // 비동기 실행: 바로 리턴, 나중에 콜백으로 결과
    String executeCommandAsync(in CommandRequest request);

    // ═══════════════════════════════════════════════
    // 시스템 정보
    // ═══════════════════════════════════════════════
    SystemMetrics getSystemMetrics();
    boolean isDeviceOwner();

    // ═══════════════════════════════════════════════
    // 키오스크 모드
    // ═══════════════════════════════════════════════
    boolean enableKioskMode(String packageName);
    boolean disableKioskMode();

    // ═══════════════════════════════════════════════
    // 앱 관리
    // ═══════════════════════════════════════════════

    // ParcelFileDescriptor: 파일을 다른 프로세스로 전달하는 방법
    boolean installPackage(in ParcelFileDescriptor apkFd, String packageName);
    boolean uninstallPackage(String packageName);

    // ═══════════════════════════════════════════════
    // 기기 제어
    // ═══════════════════════════════════════════════
    boolean lockDevice();
    boolean wipeDevice(int flags);  // ⚠️ 공장 초기화
}
```

#### Parcelable이란?

```
┌─────────────────────────────────────────────────────────────────────┐
│                    Parcelable 직렬화                                  │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│   앱 A                        전송                       앱 B       │
│                                                                      │
│   SystemMetrics 객체                                SystemMetrics   │
│   ┌──────────────┐                                  ┌──────────────┐│
│   │ cpuUsage: 45 │      Parcel (바이트 배열)        │ cpuUsage: 45 ││
│   │ ramUsage: 60 │  ─►  [45, 60, 80, ...]  ─►      │ ramUsage: 60 ││
│   │ battery: 80  │      (직렬화)  (역직렬화)         │ battery: 80  ││
│   └──────────────┘                                  └──────────────┘│
│                                                                      │
│   객체를 바이트로 변환해서 다른 프로세스로 전송!                     │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

```kotlin
// SystemMetrics.kt - Parcelable 구현

data class SystemMetrics(
    val cpuUsage: Float,
    val totalRam: Long,
    val batteryLevel: Int,
    // ...
) : Parcelable {

    // Parcel에서 읽기 (역직렬화)
    constructor(parcel: Parcel) : this(
        cpuUsage = parcel.readFloat(),
        totalRam = parcel.readLong(),
        batteryLevel = parcel.readInt(),
        // ...
    )

    // Parcel에 쓰기 (직렬화)
    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeFloat(cpuUsage)
        parcel.writeLong(totalRam)
        parcel.writeInt(batteryLevel)
        // ...
    }

    companion object CREATOR : Parcelable.Creator<SystemMetrics> {
        override fun createFromParcel(parcel: Parcel) = SystemMetrics(parcel)
        override fun newArray(size: Int) = arrayOfNulls<SystemMetrics>(size)
    }
}
```

---

### 4.2 agent 모듈 (실행자)

**목적**: 실제로 기기를 제어하는 앱입니다. Device Owner 권한이 필요합니다.

```
agent/
└── src/main/
    ├── AndroidManifest.xml          # 권한, 서비스 선언
    ├── res/xml/device_admin.xml     # Device Admin 정책
    │
    └── java/.../agent/
        ├── EDMAgentApplication.kt   # 앱 시작점
        ├── AgentActivity.kt         # UI 화면
        │
        ├── service/
        │   └── EDMService.kt        # ⭐ 핵심! AIDL 구현
        │
        ├── receiver/
        │   ├── EDMDeviceAdminReceiver.kt  # Device Admin 이벤트
        │   ├── BootReceiver.kt            # 부팅 감지
        │   └── PackageReceiver.kt         # 앱 설치/삭제 감지
        │
        └── manager/
            ├── DevicePolicyController.kt  # 기기 정책 제어
            ├── SecurityPolicyManager.kt   # 보안 정책
            ├── MetricsCollector.kt        # 시스템 정보 수집
            └── AppInstallManager.kt       # 앱 설치/삭제
```

#### EDMService.kt 상세 구조

```kotlin
@AndroidEntryPoint
class EDMService : Service() {

    // Hilt로 주입받는 매니저들
    @Inject lateinit var devicePolicyController: DevicePolicyController
    @Inject lateinit var metricsCollector: MetricsCollector
    @Inject lateinit var appInstallManager: AppInstallManager

    // ═══════════════════════════════════════════════════════
    // AIDL Binder 구현 - IEDMInterface.Stub 을 구현!
    // ═══════════════════════════════════════════════════════

    private val binder = object : IEDMInterface.Stub() {

        override fun lockDevice(): Boolean {
            verifyCallerPermission()  // 권한 확인
            return devicePolicyController.lockDevice()
        }

        override fun getSystemMetrics(): SystemMetrics {
            verifyCallerPermission()
            return metricsCollector.collectMetrics()
        }

        override fun enableKioskMode(packageName: String?): Boolean {
            verifyCallerPermission()
            return devicePolicyController.enableKioskMode(packageName!!)
        }

        // ... 기타 메서드들
    }

    // ═══════════════════════════════════════════════════════
    // 보안: 호출자 검증
    // ═══════════════════════════════════════════════════════

    private fun verifyCallerPermission() {
        val callingUid = Binder.getCallingUid()

        // 같은 앱이면 OK
        if (callingUid == Process.myUid()) return

        // 서명 권한 확인
        val result = checkCallingPermission(
            "io.github.bokchidevchan.edm.permission.BIND_EDM_SERVICE"
        )
        if (result != PERMISSION_GRANTED) {
            throw SecurityException("Permission denied")
        }
    }

    // ═══════════════════════════════════════════════════════
    // 서비스 바인딩
    // ═══════════════════════════════════════════════════════

    override fun onBind(intent: Intent?): IBinder {
        // 외부 앱이 bindService() 호출하면 binder 반환
        return binder
    }
}
```

#### 보안 흐름

```
┌─────────────────────────────────────────────────────────────────────┐
│                    보안 검증 흐름                                     │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│   SDK (앱 A)                                    Agent (앱 B)        │
│                                                                      │
│   lockDevice() 호출                                                  │
│        │                                                             │
│        ▼                                                             │
│   ┌─────────────┐         IPC         ┌─────────────────────┐      │
│   │ AIDL Proxy  │ ───────────────────►│ AIDL Stub (Binder)  │      │
│   └─────────────┘                     └──────────┬──────────┘      │
│                                                  │                  │
│                                                  ▼                  │
│                                       verifyCallerPermission()      │
│                                                  │                  │
│                                       ┌──────────┴──────────┐      │
│                                       │                     │      │
│                                       ▼                     ▼      │
│                                   권한 있음             권한 없음   │
│                                       │                     │      │
│                                       ▼                     ▼      │
│                               lockDevice() 실행    SecurityException│
│                                       │                            │
│                                       ▼                            │
│                               📱 화면 잠금                          │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

---

### 4.3 sdk 모듈 (도구)

**목적**: 다른 앱에서 Agent를 쉽게 사용할 수 있는 라이브러리입니다.

```
sdk/
└── src/main/java/.../sdk/
    ├── EDMClient.kt              # ⭐ 메인 진입점
    │
    ├── connection/
    │   ├── ConnectionManager.kt  # 서비스 연결 관리
    │   └── ConnectionState.kt    # 연결 상태 정의
    │
    └── flow/
        └── MetricsFlow.kt        # 실시간 메트릭 스트림
```

#### ConnectionManager.kt 상세

```kotlin
class ConnectionManager(private val context: Context) {

    // Agent 앱 정보
    companion object {
        private const val AGENT_PACKAGE = "io.github.bokchidevchan.edm.agent"
        private const val AGENT_SERVICE = "$AGENT_PACKAGE.service.EDMService"
    }

    // 연결 상태
    private val _connectionState = MutableStateFlow<ConnectionState>(Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    // AIDL 서비스 인스턴스 (Proxy)
    private var service: IEDMInterface? = null

    // ═══════════════════════════════════════════════════════
    // ServiceConnection - 연결 콜백
    // ═══════════════════════════════════════════════════════

    private val serviceConnection = object : ServiceConnection {

        // 연결 성공!
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            // IBinder를 AIDL 인터페이스로 변환
            // 이 순간 service는 "Proxy" 객체가 됨
            service = IEDMInterface.Stub.asInterface(binder)
            _connectionState.value = Connected

            // 서비스가 죽으면 알려달라고 등록
            binder?.linkToDeath(deathRecipient, 0)
        }

        // 연결 끊김
        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            _connectionState.value = Disconnected
        }
    }

    // ═══════════════════════════════════════════════════════
    // 연결
    // ═══════════════════════════════════════════════════════

    fun connect(): Boolean {
        // Agent 서비스로의 Intent 생성
        val intent = Intent().apply {
            setClassName(AGENT_PACKAGE, AGENT_SERVICE)
        }

        // 서비스에 바인딩 요청!
        return context.bindService(
            intent,
            serviceConnection,
            Context.BIND_AUTO_CREATE
        )
    }

    // ═══════════════════════════════════════════════════════
    // 서비스 호출 헬퍼
    // ═══════════════════════════════════════════════════════

    fun <T> withService(block: (IEDMInterface) -> T): T? {
        val currentService = service ?: return null

        return try {
            block(currentService)  // 실제 AIDL 호출
        } catch (e: Exception) {
            null
        }
    }
}
```

#### EDMClient.kt 상세

```kotlin
class EDMClient private constructor(context: Context) {

    private val connectionManager = ConnectionManager(context)

    // ═══════════════════════════════════════════════════════
    // 연결
    // ═══════════════════════════════════════════════════════

    fun connect() = connectionManager.connect()
    fun disconnect() = connectionManager.disconnect()

    val isConnected: Boolean
        get() = connectionManager.isConnected

    // ═══════════════════════════════════════════════════════
    // 기기 제어 메서드들
    // ═══════════════════════════════════════════════════════

    fun lockDevice(): Boolean {
        // connectionManager.withService 를 통해
        // 연결된 service (AIDL Proxy)의 lockDevice() 호출
        return connectionManager.withService { service ->
            service.lockDevice()
        } ?: false
    }

    fun getSystemMetrics(): SystemMetrics? {
        return connectionManager.withService { service ->
            service.systemMetrics
        }
    }

    fun enableKioskMode(packageName: String): Boolean {
        return connectionManager.withService { service ->
            service.enableKioskMode(packageName)
        } ?: false
    }

    // ═══════════════════════════════════════════════════════
    // 싱글톤
    // ═══════════════════════════════════════════════════════

    companion object {
        @Volatile private var instance: EDMClient? = null

        fun getInstance(context: Context): EDMClient {
            return instance ?: synchronized(this) {
                instance ?: EDMClient(context).also { instance = it }
            }
        }
    }
}
```

---

### 4.4 app 모듈 (데모)

**목적**: SDK 사용 방법을 보여주는 예시 앱입니다.

```kotlin
// app/src/main/.../MainActivity.kt

class MainActivity : ComponentActivity() {

    private lateinit var edmClient: EDMClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. SDK 초기화
        edmClient = EDMClient.getInstance(this)

        // 2. Agent에 연결
        edmClient.connect()

        // 3. 연결 상태 관찰
        lifecycleScope.launch {
            edmClient.connectionState.collect { state ->
                updateUI(state)
            }
        }
    }

    // 버튼 클릭 핸들러들

    fun onLockClick() {
        val success = edmClient.lockDevice()
        showResult("Lock", success)
    }

    fun onMetricsClick() {
        val metrics = edmClient.getSystemMetrics()
        showMetrics(metrics)
    }

    fun onKioskClick() {
        val success = edmClient.enableKioskMode(packageName)
        if (success) startLockTask()
    }

    override fun onDestroy() {
        super.onDestroy()
        edmClient.disconnect()
    }
}
```

---

## 5. 데이터 흐름

### 5.1 전체 아키텍처

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         전체 시스템 구조                                      │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│   ┌─────────────────────────────────────────────────────────────────────┐   │
│   │                        shared 모듈                                   │   │
│   │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐     │   │
│   │  │ IEDMInterface   │  │ CommandRequest  │  │ SystemMetrics   │     │   │
│   │  │ (AIDL)          │  │ (Parcelable)    │  │ (Parcelable)    │     │   │
│   │  └─────────────────┘  └─────────────────┘  └─────────────────┘     │   │
│   └─────────────────────────────────────────────────────────────────────┘   │
│                              │                                               │
│              ┌───────────────┼───────────────┐                              │
│              │               │               │                              │
│              ▼               ▼               ▼                              │
│   ┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐              │
│   │                 │ │                 │ │                 │              │
│   │   app 모듈      │ │   sdk 모듈      │ │  agent 모듈     │              │
│   │                 │ │                 │ │                 │              │
│   │ ┌─────────────┐ │ │ ┌─────────────┐ │ │ ┌─────────────┐ │              │
│   │ │MainActivity │ │ │ │ EDMClient   │ │ │ │ EDMService  │ │              │
│   │ └──────┬──────┘ │ │ └──────┬──────┘ │ │ └──────┬──────┘ │              │
│   │        │        │ │        │        │ │        │        │              │
│   │        │        │ │        │        │ │        ▼        │              │
│   │        │        │ │        │        │ │ ┌─────────────┐ │              │
│   │        │ SDK    │ │        │ AIDL   │ │ │DevicePolicy │ │              │
│   │        │ 사용   │ │        │ IPC    │ │ │ Controller  │ │              │
│   │        ▼        │ │        ▼        │ │ └──────┬──────┘ │              │
│   │  edmClient      │ │  service        │ │        │        │              │
│   │  .lockDevice()──┼─┼─►.lockDevice()──┼─┼────────┼────────┼──►Android   │
│   │                 │ │                 │ │        │        │   System    │
│   └─────────────────┘ └─────────────────┘ └────────┼────────┘              │
│                                                    │                        │
│                                                    ▼                        │
│                                            📱 기기 잠금!                    │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 5.2 bindService 흐름

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                    bindService() 연결 과정                                    │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│   SDK (ConnectionManager)              Android System           Agent        │
│                                                                              │
│   1. connect() 호출                                                          │
│        │                                                                     │
│        ▼                                                                     │
│   2. context.bindService(                                                    │
│        intent,                                                               │
│        serviceConnection,                                                    │
│        BIND_AUTO_CREATE                                                      │
│      )                                                                       │
│        │                                                                     │
│        └─────────────────────────►  3. Intent 전달                          │
│                                           │                                  │
│                                           ▼                                  │
│                                    4. Agent 앱 없으면 시작                   │
│                                           │                                  │
│                                           └────────────────►  5. EDMService │
│                                                                  생성/시작   │
│                                                                     │        │
│                                                               6. onBind()    │
│                                           ◄────────────────────────┘        │
│                                    7. IBinder 전달                           │
│        ◄──────────────────────────                                          │
│   8. onServiceConnected(                                                     │
│        binder                                                                │
│      )                                                                       │
│        │                                                                     │
│        ▼                                                                     │
│   9. service = IEDMInterface                                                │
│        .Stub.asInterface(binder)                                            │
│                                                                              │
│   → 이제 service.lockDevice() 등 호출 가능!                                 │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 5.3 메서드 호출 흐름

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                    lockDevice() 호출 과정                                     │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│   MainActivity          EDMClient        ConnectionManager       Agent       │
│       │                    │                    │                  │        │
│       │  lockDevice()      │                    │                  │        │
│   1.  │───────────────────►│                    │                  │        │
│       │                    │                    │                  │        │
│       │                    │  withService { }   │                  │        │
│   2.  │                    │───────────────────►│                  │        │
│       │                    │                    │                  │        │
│       │                    │                    │  service         │        │
│       │                    │                    │  .lockDevice()   │        │
│   3.  │                    │                    │─────────────────►│        │
│       │                    │                    │                  │        │
│       │                    │                    │                  │ verify │
│   4.  │                    │                    │                  │Permission
│       │                    │                    │                  │  │     │
│       │                    │                    │                  │  ▼     │
│       │                    │                    │                  │devicePolicy
│   5.  │                    │                    │                  │Controller
│       │                    │                    │                  │.lockDevice()
│       │                    │                    │                  │  │     │
│       │                    │                    │                  │  ▼     │
│       │                    │                    │                  │Android │
│   6.  │                    │                    │                  │System  │
│       │                    │                    │                  │.lockNow()
│       │                    │                    │                  │  │     │
│       │                    │                    │◄─────────────────│  │     │
│   7.  │                    │◄───────────────────│     true         │  │     │
│       │◄───────────────────│     true           │                  │  │     │
│       │      true          │                    │                  │  ▼     │
│       │                    │                    │                  │        │
│       ▼                    │                    │                  │ 📱잠금! │
│   "성공!"                  │                    │                  │        │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 6. 실제 코드로 보는 동작 원리

### 6.1 Step 1: 앱에서 SDK 초기화

```kotlin
// MainActivity.kt (app 모듈)

class MainActivity : ComponentActivity() {

    private lateinit var edmClient: EDMClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // EDMClient 싱글톤 가져오기
        edmClient = EDMClient.getInstance(this)
    }
}
```

### 6.2 Step 2: Agent에 연결

```kotlin
// MainActivity.kt
override fun onCreate(...) {
    // ...

    // Agent 서비스에 연결 요청
    val connected = edmClient.connect()

    if (!connected) {
        showError("Agent 앱이 설치되어 있지 않습니다")
    }
}
```

**내부에서 일어나는 일:**

```kotlin
// EDMClient.kt
fun connect() = connectionManager.connect()

// ConnectionManager.kt
fun connect(): Boolean {
    val intent = Intent().apply {
        setClassName(
            "io.github.bokchidevchan.edm.agent",      // Agent 패키지
            "io.github.bokchidevchan.edm.agent.service.EDMService"  // 서비스
        )
    }

    return context.bindService(
        intent,
        serviceConnection,  // 콜백
        Context.BIND_AUTO_CREATE
    )
}
```

### 6.3 Step 3: 연결 성공

```kotlin
// ConnectionManager.kt
private val serviceConnection = object : ServiceConnection {

    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
        // 중요! IBinder를 AIDL 인터페이스로 변환
        service = IEDMInterface.Stub.asInterface(binder)
        //        ↑ 이 service가 "Proxy" 객체임
        //        ↑ 이걸 통해 Agent의 메서드를 호출할 수 있음

        _connectionState.value = ConnectionState.Connected
    }
}
```

### 6.4 Step 4: 기기 잠금 요청

```kotlin
// MainActivity.kt
fun onLockButtonClick() {
    val success = edmClient.lockDevice()
    //            ↑ true면 잠금 성공!
}
```

**내부에서 일어나는 일:**

```kotlin
// EDMClient.kt
fun lockDevice(): Boolean {
    return connectionManager.withService { service ->
        service.lockDevice()  // ← AIDL 호출!
    } ?: false
}

// ConnectionManager.kt
fun <T> withService(block: (IEDMInterface) -> T): T? {
    val currentService = service ?: return null  // 연결 안됐으면 null

    return try {
        block(currentService)  // service.lockDevice() 실행
    } catch (e: Exception) {
        null
    }
}
```

### 6.5 Step 5: Agent에서 처리

```kotlin
// EDMService.kt (agent 모듈)

private val binder = object : IEDMInterface.Stub() {

    override fun lockDevice(): Boolean {
        // 1. 호출자 권한 확인
        verifyCallerPermission()

        // 2. 실제 잠금 실행
        return devicePolicyController.lockDevice()
    }
}

// DevicePolicyController.kt
fun lockDevice(): Boolean {
    return try {
        // Android 시스템 API 호출!
        devicePolicyManager.lockNow()
        true
    } catch (e: SecurityException) {
        false
    }
}
```

---

## 7. 시나리오별 흐름

### 7.1 시나리오: 키오스크 모드 활성화

```
사용자: "이 기기에서 우리 앱만 사용 가능하게 해줘"

┌─────────────────────────────────────────────────────────────────────────────┐
│                                                                              │
│   1. 관리자 앱                                                               │
│      │                                                                       │
│      │  edmClient.enableKioskMode("com.company.kiosk")                      │
│      │                                                                       │
│      ▼                                                                       │
│   2. SDK → AIDL IPC → Agent                                                 │
│      │                                                                       │
│      ▼                                                                       │
│   3. EDMService.enableKioskMode("com.company.kiosk")                        │
│      │                                                                       │
│      ├─── verifyCallerPermission() ✓                                        │
│      │                                                                       │
│      ▼                                                                       │
│   4. DevicePolicyController.enableKioskMode("com.company.kiosk")            │
│      │                                                                       │
│      ├─── isDeviceOwner 확인 ✓                                              │
│      │                                                                       │
│      ▼                                                                       │
│   5. devicePolicyManager.setLockTaskPackages(                               │
│         adminComponent,                                                      │
│         arrayOf("com.company.kiosk")                                        │
│      )                                                                       │
│      │                                                                       │
│      ▼                                                                       │
│   6. 결과: com.company.kiosk 앱이 startLockTask() 호출 가능                 │
│                                                                              │
│      이제 사용자는:                                                          │
│      • 홈 버튼 사용 불가                                                     │
│      • 최근 앱 버튼 사용 불가                                                │
│      • 상태바 접근 불가                                                      │
│      • 키오스크 앱만 사용 가능!                                              │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 7.2 시나리오: 앱 원격 설치

```
사용자: "직원 폰에 업무용 앱 설치해줘"

┌─────────────────────────────────────────────────────────────────────────────┐
│                                                                              │
│   1. 관리자 앱이 APK 파일 다운로드                                           │
│      │                                                                       │
│      │  val apkFile = File("/sdcard/Download/work_app.apk")                 │
│      │                                                                       │
│      ▼                                                                       │
│   2. edmClient.installPackage(apkFile, "com.company.workapp")               │
│      │                                                                       │
│      │  내부에서:                                                            │
│      │  val pfd = ParcelFileDescriptor.open(apkFile, MODE_READ_ONLY)        │
│      │  // 파일을 다른 프로세스로 전달 가능한 형태로 변환                    │
│      │                                                                       │
│      ▼                                                                       │
│   3. SDK → AIDL IPC → Agent                                                 │
│      │                                                                       │
│      │  pfd (ParcelFileDescriptor)가 Agent로 전달됨                         │
│      │                                                                       │
│      ▼                                                                       │
│   4. EDMService.installPackage(pfd, "com.company.workapp")                  │
│      │                                                                       │
│      ▼                                                                       │
│   5. AppInstallManager.installPackage(pfd, packageName)                     │
│      │                                                                       │
│      ├─── isDeviceOwner 확인 ✓                                              │
│      │                                                                       │
│      ▼                                                                       │
│   6. PackageInstaller API 사용 (사용자 동의 없이 설치!)                      │
│      │                                                                       │
│      │  val session = packageInstaller.openSession(sessionId)               │
│      │  session.openWrite("app", 0, -1).use { out ->                        │
│      │      FileInputStream(pfd.fileDescriptor).copyTo(out)                 │
│      │  }                                                                    │
│      │  session.commit(...)                                                  │
│      │                                                                       │
│      ▼                                                                       │
│   7. 결과: 앱이 조용히 설치됨!                                               │
│      (Device Owner 권한이 있어서 사용자 확인 없이 설치 가능)                 │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 7.3 시나리오: 실시간 모니터링

```
사용자: "모든 직원 폰의 상태를 실시간으로 보여줘"

┌─────────────────────────────────────────────────────────────────────────────┐
│                                                                              │
│   관리자 앱                            Agent (각 직원 폰)                    │
│                                                                              │
│   // 1. 메트릭 Flow 구독                                                     │
│   lifecycleScope.launch {                                                    │
│       edmClient.metricsUpdates.collect { metrics ->                         │
│           updateDashboard(metrics)                                           │
│       }                                                                      │
│   }                                                                          │
│        │                                                                     │
│        │                               // 2. Agent가 주기적으로 수집         │
│        │                               MetricsCollector.collectMetrics()    │
│        │                                    │                                │
│        │                                    ├── CPU 사용률                   │
│        │                                    ├── RAM 사용량                   │
│        │                                    ├── 배터리 잔량                  │
│        │                                    ├── 네트워크 상태                │
│        │                                    └── 화면 상태                    │
│        │                                    │                                │
│        │                               // 3. 콜백으로 전송                   │
│        │◄──────────────────────────────callback.onMetricsUpdated(metrics)   │
│        │                                                                     │
│        ▼                                                                     │
│   // 4. UI 업데이트                                                          │
│   ┌─────────────────────────────────────┐                                   │
│   │      직원 기기 대시보드              │                                   │
│   ├─────────────────────────────────────┤                                   │
│   │  기기 A: CPU 45% | RAM 60% | 🔋 78%  │                                   │
│   │  기기 B: CPU 23% | RAM 45% | 🔋 92%  │                                   │
│   │  기기 C: CPU 67% | RAM 80% | ⚠️ 15%  │  ← 배터리 부족 경고!             │
│   └─────────────────────────────────────┘                                   │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 정리

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         모듈별 역할 요약                                      │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│   📜 shared                                                                  │
│   ├── AIDL 인터페이스 정의 (IEDMInterface)                                   │
│   ├── Parcelable 데이터 클래스 (CommandRequest, SystemMetrics)              │
│   └── Agent와 SDK가 공유하는 "계약"                                          │
│                                                                              │
│   🤖 agent                                                                   │
│   ├── Device Owner 권한으로 실제 기기 제어                                   │
│   ├── EDMService: AIDL Stub 구현 (서버 역할)                                │
│   ├── DevicePolicyController: Android 시스템 API 호출                       │
│   └── 백그라운드에서 항상 실행                                               │
│                                                                              │
│   🔧 sdk                                                                     │
│   ├── 다른 앱에서 사용하는 라이브러리                                        │
│   ├── EDMClient: 개발자가 사용하는 API                                      │
│   ├── ConnectionManager: Agent 서비스 연결 관리                             │
│   └── AIDL Proxy를 통해 Agent와 통신                                        │
│                                                                              │
│   📱 app                                                                     │
│   ├── SDK 사용 예시                                                          │
│   ├── MainActivity: 버튼으로 각 기능 테스트                                  │
│   └── 개발 참고용 데모 앱                                                    │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 핵심 포인트

1. **AIDL**: 앱 간 통신을 위한 인터페이스 정의 언어
2. **Parcelable**: 데이터를 다른 프로세스로 전달하기 위한 직렬화
3. **bindService**: 다른 앱의 Service에 연결하는 방법
4. **Device Owner**: 최고 수준의 기기 제어 권한
5. **Stub/Proxy 패턴**: 서버(Agent)는 Stub 구현, 클라이언트(SDK)는 Proxy 사용
