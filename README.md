# EDM (Enterprise Device Management) System

> Android 기기를 원격으로 관리하는 Enterprise MDM 솔루션

## Overview

기업용 Android 기기 관리 시스템입니다. Device Owner API를 활용하여 키오스크 모드, 원격 잠금, 앱 관리 등 엔터프라이즈 수준의 기기 제어 기능을 제공합니다.

```
┌─────────────┐         ┌─────────────────────┐        ┌────────────┐
│   Admin     │◄─HTTPS─►│   NestJS C&C Server │◄─MQTT─►│  Android   │
│   Console   │         │   (PostgreSQL)      │        │  Devices   │
└─────────────┘         └─────────────────────┘        └────────────┘
```

## Tech Stack

| Layer | Technology |
|-------|------------|
| **Android Agent** | Kotlin, Device Owner API, AIDL, Hilt, Coroutines |
| **Android SDK** | Kotlin, Flow, Service Binding |
| **Server** | NestJS, TypeScript, Prisma, PostgreSQL |
| **Real-time** | MQTT (Mosquitto), FCM |
| **Infrastructure** | Docker, Redis |

---

## Architecture

### Multi-Module 구조

```
AndroidEMDSDKTest/
├── shared/          # AIDL 인터페이스 & 공통 모델
├── agent/           # Device Owner 앱 (APK)
├── sdk/             # 클라이언트 라이브러리 (AAR)
└── app/             # SDK 사용 예시
```

### 왜 이렇게 설계했는가?

**문제**: Device Owner 권한은 기기당 **1개 앱만** 가질 수 있음

**해결**: Agent-SDK 분리 아키텍처

```
┌─────────────────────────────────────────────────────────────────────┐
│                                                                      │
│   Agent (Device Owner)                                               │
│   └── 기기당 1개, 모든 제어 권한 보유                                │
│                                                                      │
│          ▲                                                           │
│          │ AIDL (Binder IPC)                                        │
│          ▼                                                           │
│                                                                      │
│   고객사 앱 A (SDK 포함) ──┐                                         │
│   고객사 앱 B (SDK 포함) ──┼── 여러 앱이 동시에 Agent 사용 가능      │
│   고객사 앱 C (SDK 포함) ──┘                                         │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

---

## Key Features

### 1. AIDL 기반 IPC 통신

프로세스 간 통신을 위해 Android의 Binder 메커니즘 활용

```kotlin
// AIDL 인터페이스 정의
interface IEDMInterface {
    boolean lockDevice();
    boolean enableKioskMode(String packageName);
    SystemMetrics getSystemMetrics();
    boolean installPackage(in ParcelFileDescriptor apkFd, String packageName);
}
```

**왜 AIDL인가?**
- HTTP 토큰 인증: ~10-100ms
- Binder IPC: ~0.1ms (**100배 빠름**)
- 커널이 UID를 보장하여 위조 불가능

### 2. 보안 모델

```kotlin
// Signature-level Permission
private fun verifyCallerPermission() {
    val callingUid = Binder.getCallingUid()  // 커널이 제공, 위조 불가

    val result = checkCallingPermission(
        "io.github.bokchidevchan.edm.permission.BIND_EDM_SERVICE"
    )
    if (result != PERMISSION_GRANTED) {
        throw SecurityException("Permission denied")
    }
}
```

**3-Layer 보안**:
| Layer | 방어 대상 | 구현 |
|-------|----------|------|
| Binder UID | SDK 위조 | `Binder.getCallingUid()` |
| Server Auth | Agent 위조 | JWT + Device Token |
| Integrity | 루팅/탈옥 | SafetyNet API |

### 3. Device Owner 기능

```kotlin
class DevicePolicyController {
    // 키오스크 모드 - 특정 앱만 실행 가능
    fun enableKioskMode(packageName: String): Boolean

    // 원격 잠금
    fun lockDevice(): Boolean

    // 사용자 제한 (카메라, USB, 블루투스 등)
    fun setCameraDisabled(disabled: Boolean): Boolean

    // Silent Install - 사용자 동의 없이 앱 설치
    fun installPackage(apkFd: ParcelFileDescriptor): Boolean

    // 원격 초기화
    fun wipeDevice(flags: Int): Boolean
}
```

### 4. 실시간 모니터링

```kotlin
data class SystemMetrics(
    val cpuUsage: Float,
    val totalRam: Long,
    val availableRam: Long,
    val batteryLevel: Int,
    val networkType: String,
    val isScreenOn: Boolean,
    // ...
)
```

---

## Server Architecture

### NestJS + Prisma 구조

```
emd-cnc-server/
├── src/
│   ├── auth/           # JWT 인증 (User + Device)
│   ├── devices/        # 기기 등록 및 관리
│   ├── commands/       # 명령 디스패처
│   ├── telemetry/      # 메트릭 수집 및 알림
│   ├── mqtt/           # 실시간 통신
│   └── files/          # S3 파일 배포
└── prisma/
    └── schema.prisma   # DB 스키마
```

### 명령 전달 흐름

```
Admin Console
     │
     ▼
┌─────────────┐
│   Server    │
│  (NestJS)   │
└─────┬───────┘
      │
      ├──────────────────┐
      │                  │
      ▼                  ▼
┌─────────────┐    ┌─────────────┐
│    MQTT     │    │     FCM     │
│  (Primary)  │    │  (Fallback) │
└─────┬───────┘    └──────┬──────┘
      │                   │
      └─────────┬─────────┘
                │
                ▼
         ┌─────────────┐
         │   Agent     │
         │  (Android)  │
         └─────────────┘
```

---

## 배포 구조

### 고객사에 전달하는 산출물

```
delivery/
├── agent/
│   └── edm-agent-v1.0.0.apk      # 기기에 설치
│
├── sdk/
│   ├── edm-sdk-v1.0.0.aar        # 고객 앱에 포함
│   └── edm-shared-v1.0.0.aar     # AIDL 모델
│
└── docs/
    └── integration-guide.pdf
```

### 고객 기기 구성

```
키오스크 기기
│
├── 📦 EDM Agent (APK)
│      └── Device Owner 권한
│      └── 백그라운드 Service
│
└── 📦 고객사 앱 (APK)
       └── SDK (AAR) 포함
       └── 사용자 인터페이스
```

---

## SDK 사용 예시

```kotlin
class KioskActivity : AppCompatActivity() {

    private lateinit var edmClient: EDMClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // SDK 초기화 및 Agent 연결
        edmClient = EDMClient.getInstance(this)
        edmClient.connect()

        // 연결 상태 관찰
        lifecycleScope.launch {
            edmClient.connectionState.collect { state ->
                when (state) {
                    is ConnectionState.Connected -> onAgentConnected()
                    is ConnectionState.Failed -> showError(state.reason)
                }
            }
        }
    }

    // 키오스크 모드 활성화
    private fun enableKiosk() {
        if (edmClient.enableKioskMode(packageName)) {
            startLockTask()  // 이 앱만 사용 가능
        }
    }

    // 시스템 메트릭 조회
    private fun showMetrics() {
        val metrics = edmClient.getSystemMetrics()
        // CPU, RAM, Battery 등 표시
    }
}
```

---

## Project Structure

```
AndroidEMDSDKTest/
│
├── shared/                          # 공통 모듈
│   └── src/main/
│       ├── aidl/                    # AIDL 인터페이스
│       │   ├── IEDMInterface.aidl
│       │   └── IEDMCallback.aidl
│       └── java/                    # Parcelable 모델
│           └── model/
│               ├── CommandRequest.kt
│               ├── CommandResult.kt
│               └── SystemMetrics.kt
│
├── agent/                           # Device Owner 앱
│   └── src/main/java/
│       ├── service/
│       │   └── EDMService.kt        # AIDL Stub 구현
│       ├── manager/
│       │   ├── DevicePolicyController.kt
│       │   ├── SecurityPolicyManager.kt
│       │   └── MetricsCollector.kt
│       └── receiver/
│           └── EDMDeviceAdminReceiver.kt
│
├── sdk/                             # 클라이언트 SDK
│   └── src/main/java/
│       ├── EDMClient.kt             # Public API
│       └── connection/
│           └── ConnectionManager.kt  # Service Binding
│
├── app/                             # 데모 앱
│
├── emd-cnc-server/                  # NestJS 서버
│   └── src/
│       ├── auth/
│       ├── devices/
│       ├── commands/
│       ├── telemetry/
│       ├── mqtt/
│       └── files/
│
└── docs/
    ├── ARCHITECTURE.md              # 상세 아키텍처
    └── QNA.md                       # 기술 Q&A
```

---

## Getting Started

### Prerequisites

- Android Studio Hedgehog+
- JDK 11+
- Node.js 18+
- PostgreSQL 14+
- Docker (optional)

### Android Build

```bash
# 전체 빌드
./gradlew build

# Agent APK 생성
./gradlew :agent:assembleDebug

# SDK AAR 생성
./gradlew :sdk:assembleRelease
```

### Server Setup

```bash
cd emd-cnc-server

# 의존성 설치
npm install

# DB 마이그레이션
npx prisma migrate dev

# 서버 실행
npm run start:dev
```

### Device Owner 설정

```bash
# 1. 기기의 모든 계정 제거 후
adb shell dpm set-device-owner \
    io.github.bokchidevchan.edm.agent/.receiver.EDMDeviceAdminReceiver
```

---

## Documentation

- [Architecture Guide](docs/ARCHITECTURE.md) - 상세 아키텍처 문서
- [Q&A](docs/QNA.md) - 기술적 의사결정 Q&A

---

## License

This project is for portfolio/demonstration purposes.
