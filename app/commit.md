---
description: 커밋 생성 - 현재 변경사항을 분석하고 커밋을 생성합니다
allowed-tools: Bash(git:*), Read, Grep
---

# 커밋 생성

당신은 리드 레벨의 개발자입니다.
현재 변경사항을 분석하고 적절한 커밋 메시지와 함께 커밋을 생성해주세요.
한국어로 메세지를 작성해줘
클로드가 했다고 적지마
Co-Authored-By: Claude Opus 4.5 <noreply@anthropic.com> <- 이런 내용을 적지마


## 실행 순서

1. `git status`로 현재 작업 상태 확인
2. `git diff`로 unstaged 변경사항 확인
3. `git diff --staged`로 staged 변경사항 확인
4. `git log --oneline -5`로 최근 커밋 스타일 확인
5. 변경사항 분석 및 커밋 메시지 작성
6. `git add` 및 `git commit` 실행

## 중요 규칙

- **변경사항이 없으면 커밋하지 마세요**
- **커밋 전 보안 검토 필수** (API 키, 시크릿 노출 여부)
- **논리적 단위로 커밋 분리** (한 커밋에 여러 기능 금지)
- **의미 있는 커밋 메시지 작성**

---

## 1) 커밋 메시지 규칙

커밋 메시지 형식:
```
<이모지> <type>(<scope>): <subject>

<body> (선택)

<footer> (선택)
```

### Type + Emoji 매핑

| Type | Emoji | 설명 |
|------|-------|------|
| feat | ✨ | 새로운 기능 추가 |
| fix | 🐛 | 버그 수정 |
| hotfix | 🚑 | 긴급 수정 |
| refactor | ♻️ | 코드 리팩토링 |
| perf | 🚀 | 성능 개선 |
| test | ✅ | 테스트 추가/수정 |
| docs | 📚 | 문서 변경 |
| style | 🎨 | 코드 스타일 변경 |
| ui | 💄 | UI/UX 관련 변경 |
| chore | 🧹 | 빌드/설정 관련 |
| config | 🔧 | 설정 파일 변경 |
| build | 🧰 | 빌드 관련 변경 |
| deps | 📦 | 의존성 변경 |
| ci | 🤖 | CI/CD 설정 변경 |
| db | 🗃️ | DB 스키마/쿼리 변경 |
| security | 🔒 | 보안 관련 수정 |
| arch | 🧱 | 아키텍처 구조 변경 |
| module | 🧩 | 모듈 구조 변경 |
| di | 💉 | 의존성 주입 관련 |
| i18n | 🌍 | 다국어/로케일 |
| cleanup | 🧼 | 불필요한 코드 제거 |
| revert | ⏪ | 커밋 되돌리기 |
| init | 🎉 | 프로젝트 초기화 |
| wip | 🚧 | 작업 중 (Work In Progress) |

---

## 2) 커밋 메시지 작성 가이드

### Subject (제목)
- 50자 이내로 작성
- 명령문으로 작성 (Add, Fix, Update 등)
- 끝에 마침표 없음
- 첫 글자 대문자

### Body (본문) - 선택
- 72자마다 줄바꿈
- **무엇을**, **왜** 변경했는지 설명
- **어떻게**는 코드가 설명함

### Footer (꼬리말) - 선택
- Breaking Changes 명시
- Issue 참조 (Fixes #123, Closes #456)

---

## 3) 변경사항 분석 체크리스트

### 🔍 변경 범위 파악
- 변경된 파일 수 및 라인 수
- 신규 파일 vs 수정 파일
- 변경 유형 (기능/버그/리팩토링 등)

### 🔒 보안 검토
- [ ] API 키, 시크릿 노출 없음
- [ ] 하드코딩된 credentials 없음
- [ ] 민감 정보 로깅 없음
- [ ] .env 파일이 .gitignore에 포함됨

### ✂️ 커밋 분리 필요 여부
- 서로 다른 기능이 섞여 있는가?
- 논리적으로 분리 가능한가?

---

## 4) 커밋 명령어

### 모든 변경사항 커밋
```bash
git add -A && git commit -m "<커밋 메시지>"
```

### 특정 파일만 커밋
```bash
git add <파일경로> && git commit -m "<커밋 메시지>"
```

### 멀티라인 커밋 메시지
```bash
git commit -m "$(cat <<'EOF'
✨ feat(auth): Add login functionality

- Implement JWT token authentication
- Add login form validation
- Create auth middleware

Closes #123
EOF
)"
```

---

## 5) 결과 출력 형식

```
## 📋 변경사항 요약
- 변경 파일: <n>개
- 추가: +<n> 라인
- 삭제: -<n> 라인

## 🔒 보안 체크
- [x] API 키/시크릿 노출 없음
- [x] 민감 정보 로깅 없음

## ✍️ 커밋 정보
- 타입: <type>
- 스코프: <scope>
- 메시지: <커밋 메시지>

## ✅ 커밋 완료
<커밋 해시> <커밋 메시지>
```

---

## 6) 커밋 히스토리 페이지 업데이트

커밋 **전에** `/commits` 페이지에 해당 커밋 기록을 먼저 추가한 후, 함께 커밋합니다.

### 업데이트 대상 파일
`frontend/src/domains/commitHistory/pages/CommitHistoryPage.tsx`

### 업데이트 방법
1. `COMMIT_HISTORY` 배열의 맨 앞에 새 커밋 추가
2. 형식: `{ date: 'YYYY-MM-DD', message: '<이모지> <커밋 메시지>' }`
3. 날짜는 오늘 날짜 사용
4. 메시지는 커밋 메시지에서 `<type>(<scope>):` 부분을 제외한 subject만 사용

### 예시
커밋 메시지가 `✨ feat(auth): 로그인 기능 추가`인 경우:
```typescript
{ date: '2025-01-24', message: '✨ 로그인 기능 추가' },
```

### 실행 순서
1. 커밋 메시지 결정
2. CommitHistoryPage.tsx에 커밋 기록 추가
3. 원래 변경사항 + CommitHistoryPage.tsx 변경사항을 **하나의 커밋**으로 생성

**중요: 별도의 "커밋 히스토리 동기화" 커밋을 만들지 않습니다.**

---

## 주의사항

### 변경사항이 없는 경우
```
ℹ️ 커밋할 변경사항이 없습니다.
현재 워킹 디렉토리가 깨끗합니다.
```

### 보안 문제 발견 시
```
⚠️ 보안 검토 결과 문제가 발견되었습니다:
- <문제 파일>: <문제 내용>

해당 파일을 수정한 후 다시 시도해주세요.
```

### 커밋 분리 권장 시
```
💡 다음과 같이 커밋을 분리하는 것을 권장합니다:
1. <첫 번째 커밋 내용>
2. <두 번째 커밋 내용>

분리해서 커밋할까요?
```