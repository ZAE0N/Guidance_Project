# Guidance_Project
2026 3rd year 1st semester Start-Up Project

# 🏛️ 길라잡이 — 한국 역사·문화유산 AI 가이드 (Korean History Tour)

네이버 맵 API와 AI 챗봇을 결합한 **테마 집중형 역사·문화유산 가이드 서비스**입니다.
기존의 API 호출 위주 기능을 개선하여 챗봇의 역할을 강화하고, RAG 기술과 실제 장소 선조회(Google Places)를 통해 정보의 정확도(할루시네이션 억제)를 높였습니다.

---

## 📑 목차
1. [기존 문제점 및 개선 방향](#-기존-문제점-및-개선-방향)
2. [주요 기능](#-주요-기능)
3. [프로젝트 구조](#-프로젝트-구조)
4. [핵심 동작 흐름 — 지도 표시](#-핵심-동작-흐름--지도-표시)
5. [UI 구성](#-ui-구성)
6. [기능 명세](#-기능-명세)
7. [이메일 인증 로직](#-이메일-인증-로직)
8. [챗봇 및 기술 스택](#-챗봇-및-기술-스택)
9. [API 엔드포인트](#-api-엔드포인트)
10. [데이터베이스 설계](#-데이터베이스-설계)
11. [시스템 아키텍처](#-시스템-아키텍처)
12. [빌드 및 실행](#-빌드-및-실행)
13. [향후 개선 필요점](#-향후-개선-필요점)
14. [개발 로그](#-개발-로그)

---

## 🚀 기존 문제점 및 개선 방향
* **기존 문제점:** 네이버 맵 API를 부르는 기능이 대부분이어서 챗봇의 기능 약화
* **개선:** 네이버 맵 API를 그대로 사용하며, 챗봇의 기능을 할 수 있도록 테마를 집중시키고, 할루시네이션을 극복하기 위한 알고리즘 도입
  * **RAG** 기반 답변 정확도 향상
  * GPT가 좌표를 임의 생성하지 않도록, 답변 전 **Google Places 실제 장소 선조회** 후 좌표를 주입

---

## ✨ 주요 기능

| 기능 | 설명 |
|------|------|
| 로그인 / 회원가입 | 이메일+비밀번호, Google 소셜 로그인, 게스트 로그인 |
| 이메일 인증 | 6자리 인증번호 메일 발송(Gmail SMTP), 5분 만료 / 1분 재전송 제한 |
| AI 채팅 | GPT-4o-mini 기반 문화유산·맛집 안내, 세션별 대화 히스토리 관리 |
| 이미지 분석 | 카메라/갤러리 이미지 → GPT Vision으로 분석 |
| 사진 번역 | '번역' 버튼으로 메뉴판·안내판·표지석·문화유산 사진을 **설정 언어**로 번역(+구조물 설명·감상) |
| 지도 표시 | AI 추천 장소를 Naver Map에 마커로 표시 (Google Places 연동). 위치 기반 질의 시 **지도 버튼 무조건 표시**(GPT JSON 누락 시 선조회 장소로 폴백) |
| 맛집 제외 필터 | "돼지고기 제외" 등 요청 시 상호명·카테고리 기반으로 후보에서 제외(돼지·소고기·닭·해산물·매운) |
| TTS | OpenAI tts-1로 AI 답변 음성 재생 (음성 9종 / 속도 3단계 선택). **재생/정지 아이콘 토글** |
| 음성 입력 | Android 음성 인식(SpeechRecognizer)으로 채팅 입력 |
| 대화 히스토리 | 세션 저장·불러오기·이름변경·삭제 (이미지 포함) |
| 히스토리 압축 | (로그인) 세션이 **20턴 초과** 시 오래된 대화를 GPT로 누적 요약해 재사용 → **OpenAI 입력 토큰 절약**. 원본 대화는 `chat_logs`에 그대로 보존(열람 영향 없음) |
| 다국어 | 5개 언어(한·영·중·일·러) — **UI 번역 + 챗봇 응답 언어**가 설정 언어를 따름 |
| 사용자 가이드 | 상단 도움말 버튼(공유 옆)으로 기능 안내 다이얼로그 표시(5개 언어) |
| 설정 | 글자 크기, 언어, AI 답변 스타일, TTS 음성·속도, 테마(라이트/다크) |

---

## 📂 프로젝트 구조

```
Guidance_Project/                        ← Android 앱 (Java)
└─ app/src/main/java/com/inhatc/guidanceproject/
   ├─ [Activity]   LoginActivity, SignUpActivity, FindPasswordActivity,
   │               ResetPasswordActivity, ChattingActivity, MapLogicActivity,
   │               SettingsActivity, BaseActivity(공통 설정 적용)
   ├─ [네트워크]    ApiClient / RetrofitClient (Retrofit·OkHttp 설정),
   │               GuidanceApi, PythonApi, GooglePlacesApi
   ├─ [모델/DTO]   AskRequest·AskResponse, ChatRequest·ChatResponse,
   │               Login/Signup/GoogleLogin Req·Res, ResetPasswordRequest,
   │               CheckEmailRequest, RenameSessionRequest, TtsApiRequest,
   │               PlaceResponse, ChatMessage, History/Session Item·Message
   ├─ [어댑터]      ChatAdapter(말풍선), SessionAdapter(히스토리 목록)
   └─ [기타]        EmailSender(Gmail SMTP), GuidanceApplication

   app/src/main/res/
   ├─ layout/    activity_*(login·sign_up·find/reset_password·chatting·
   │             maplogic·settings·main), item_chat(_ai/_user), item_session,
   │             spinner_*
   ├─ drawable/  ic_*(아이콘), bg_*(배경·버튼 스타일)  +drawable-night(다크)
   ├─ values/    strings·colors·themes·styles·dimens
   ├─ values-ko/ja/zh/ru/   다국어 문자열(영어는 기본 values 폴백)
   ├─ values-night/         다크 테마 색상·테마
   └─ values-sw360dp/sw480dp/  화면폭별 반응형 치수

C:\LLM_Project\Guidance_Project           ← FastAPI 백엔드 (Python 3.12, 별도 저장소)
   ├─ main.py          FastAPI 앱 본체 — 전체 엔드포인트 정의
   ├─ clients.py       OpenAI·Supabase·Google 클라이언트 + RAG 검색 함수
   ├─ ingest_pdf.py    PDF → 청킹 → 임베딩 → Supabase 적재 스크립트
   ├─ requirements.txt 의존성 목록
   ├─ Procfile         web: uvicorn main:app (Heroku/PaaS용)
   ├─ guidance.service systemd 유닛 파일 (EC2 자동 구동)
   ├─ .env             비밀키 (Git 제외) — OPENAI / SUPABASE / GOOGLE
   └─ Data/PDF/        RAG 적재용 PDF 원본
                                          ※ venv 가상환경은 상위 디렉터리(C:\LLM_Project\venv)에 위치
```

> ⚠️ 패키지명은 `com.inhatc.guidanceproject` (언더스코어 없음) 입니다.

---

## 🗺️ 핵심 동작 흐름 — 지도 표시

```
사용자 메시지 입력
  → ChattingActivity.fetchPlacesAndAsk()
      키워드 감지: 맛집 / 박물관 / 궁(궁궐) / 문화재·유적·왕릉·탐방·관광
      → Google Places API (Nearby Search, 50km 반경) 실제 장소 선조회
      → AskRequest.restaurants 에 실제 장소명 + 좌표 포함
  → FastAPI /ask
      → restaurants_block 을 GPT 시스템 프롬프트에 삽입
      → GPT가 실제 장소명·좌표로 JSON 생성
      → {"places":[{"name":"경복궁","type":"heritage","lat":37.xx,"lng":126.xx}]}
  → ChattingActivity.extractJson() → 지도 버튼 표시
      ※ GPT가 JSON을 누락해도 선조회 장소로 폴백 JSON 생성 → 위치 기반 질의 시 지도 버튼 무조건 표시
      ※ 답변 표시 텍스트는 JSON 본문·코드펜스(```json```) 제거(cleanDisplay)
  → 지도 버튼 클릭 → MapLogicActivity
      → 장소명으로 Google Places 재검색 → Naver Map 마커 표시
```

**GPT 시스템 프롬프트 핵심 규칙**
- 추천 개수: 맛집 5곳 / 박물관 5곳 / 궁궐 5곳
- 특정 장소 한 곳만 물으면(예: "경복궁 위치 알려줘") 그 장소만 안내·지도 표시
- 궁궐은 경복궁·창덕궁·덕수궁·창경궁·경희궁 5곳만
- 박물관·궁궐은 서울(위도 37.4~37.7 / 경도 126.7~127.2) 내에서만
- 장소 추천·위치 안내·탐방 코스 → 답변 끝에 JSON 필수 출력
- 일반 질문·역사 설명 → JSON 출력 금지

---

## 🎨 UI 구성

### 🔐 로그인 및 인증
* **로그인:** 로고와 이름 포함. ID/비밀번호 입력 필드. 하단에 '비밀번호 찾기' 및 '회원가입' 배치. 구글 로그인 및 게스트(비회원) 로그인 지원.
* **회원가입:** 이메일 인증 방식(인증번호 5분 만료). 사용 언어 선택(챗봇 발화 언어 결정).
* **비밀번호 찾기:** 이메일 인증 후 비밀번호 변경 창으로 전환.
* **비밀번호 수정:** 새 비밀번호 입력·확인 후 로그인 페이지로 이동.

### 📱 메인 서비스 화면
* **메인 채팅 화면:** 챗봇과의 대화 인터페이스. 프롬프트 엔지니어링을 통한 지도 표기, 이미지 첨부, 음성 입력, TTS 재생, 햄버거 메뉴(세션 히스토리) 포함.
* **지도 화면:** 메인 채팅에서 지도 선택 시 전환. 선택된 설정에 따른 위치 마커 표시 및 스크롤 UI 제공.
* **설정 화면:** 테마, 글자 크기, 언어, AI 답변 스타일, TTS 음성·속도 설정.

---

## ⚙️ 기능 명세 (Functionalities)
`*` 표시: 필수 기능 / CRUD: 각 권한별 표기

| 구분 | 주요 기능 | 상세 내용 |
| :--- | :--- | :--- |
| **로그인** | ID/PW 확인*, 구글 로그인, 게스트 로그인 | 사용자 인증 처리 |
| **회원가입** | 이메일 형식/중복(PK)*, 인증 확인*, PW 유효성/일치* | **DB - CR** |
| **PW 찾기** | 이메일 형식 확인, 인증 확인* | 인증 프로세스 |
| **PW 수정** | PW 유효성/일치 검사* | **DB - RU** |
| **메인 채팅** | 채팅 표기*, 챗봇 연동(Python)*, 지도 연동*, 이미지 분석, 음성 입력, TTS | **DB - CRUD** |
| **지도 화면** | 네이버 맵 API 연동*, 마커 표시*, 채팅 UI 구현* | **DB - RU** |
| **세션 관리** | 세션 저장/불러오기/이름변경/삭제 | **DB - CRUD** |
| **설정** | 글자 크기·언어·AI 스타일·TTS·테마 | 로컬(SharedPreferences) |

---

## 📧 이메일 인증 로직

회원가입 시 **클라이언트(앱) 측에서 직접** 인증번호를 생성·검증합니다. (`EmailSender.java`, `SignUpActivity.java`)

| 항목 | 내용 |
|------|------|
| 인증번호 | 6자리 숫자 랜덤 생성 (`%06d`) |
| 발송 | Gmail SMTP (`smtp.gmail.com:587`, STARTTLS, 앱 비밀번호 인증) |
| **만료 시간** | **5분** (`CODE_VALID_MS = 5 * 60 * 1000`) — `codeExpiryTime` 과 현재 시각 비교, 초과 시 인증 거부 후 상태 초기화 |
| 재전송 제한 | **1분** 쿨다운 (`RESEND_COOL_MS`) — `CountDownTimer`로 버튼 비활성화 |
| 검증 방식 | 발송 시각의 코드·만료시각을 앱 메모리에 보관 → 입력값과 대조 |
| 비밀번호 규칙 | 최소 8자 + 영문·숫자 조합, 확인란 일치 검사 |

> 인증 완료 후에만 회원가입 API 호출이 가능하며, 이메일은 가입 진행 중 수정 불가(재인증 필요)로 잠깁니다.

---

## 🌐 다국어 처리

설정에서 언어를 바꾸면 **UI 번역**과 **챗봇 응답 언어**가 모두 해당 언어를 따릅니다. 지원: 한국어 / English / 中文 / 日本語 / Русский

**1) UI 언어** (`BaseActivity.java`, `SettingsActivity.java`)
- 선택 → SharedPreferences `language` 저장 → `recreate()`로 화면 재생성
- 모든 Activity가 `BaseActivity`를 상속, `attachBaseContext()`에서 저장된 언어를 `Locale`로 적용
- 리소스: `values-ko/ja/zh/ru` (영어는 기본 `values` 폴백)

**2) 챗봇 응답 언어** (`AskRequest.language` → 백엔드 `/ask`)
- `ChattingActivity.getChatLanguage()`가 설정값을 `Korean/English/Chinese/Japanese/Russian`으로 변환해 텍스트·이미지 요청 모두에 포함
- 백엔드는 `ChatRequest.language`를 받아 시스템 프롬프트에 *"사용자가 어떤 언어로 질문하든 반드시 {언어}로 답변"* 지시를 주입 (값이 없으면 사용자가 쓴 언어를 따름)
- 예) 한국어로 질문해도 설정이 English면 영어로 응답

---

## 🤖 챗봇 및 기술 스택
### Tech Stack
![Java](https://img.shields.io/badge/Java-007396?style=for-the-badge&logo=openjdk&logoColor=white)
![Android Studio](https://img.shields.io/badge/Android%20Studio-3DDC84?style=for-the-badge&logo=android-studio&logoColor=white)
![Python](https://img.shields.io/badge/Python-3776AB?style=for-the-badge&logo=python&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-005571?style=for-the-badge&logo=fastapi)
![Supabase](https://img.shields.io/badge/Supabase-3ECF8E?style=for-the-badge&logo=supabase&logoColor=white)
![OpenAI](https://img.shields.io/badge/OpenAI-412991?style=for-the-badge&logo=openai&logoColor=white)

| 영역 | 사용 기술 |
|------|-----------|
| **앱** | Java (minSdk 35 / targetSdk 36 / compileSdk 36), Java 11 |
| **지도** | Naver Maps SDK 3.23, Google Places API (Nearby Search) |
| **위치** | Google Play Services Location (FusedLocation) |
| **인증** | Google Sign-In (Play Services Auth), Gmail SMTP(JavaMail/android-mail) |
| **네트워크** | Retrofit2 2.9 + Gson Converter, OkHttp |
| **AI** | OpenAI GPT-4o-mini(텍스트·이미지), TTS(tts-1), 임베딩(text-embedding-3-small) |
| **RAG** | pypdf, langchain-text-splitters, Supabase pgvector |
| **백엔드** | FastAPI 0.136 + uvicorn (Python 3.12) |
| **DB** | Supabase (PostgreSQL + pgvector) |
| **배포** | AWS EC2 (`15.165.117.153`), nginx 리버스 프록시, root_path=`/guidance`, systemd |

### 챗봇 연동 상세
* **엔진:** FastAPI 기반 Python 챗봇 로직, OpenAI GPT-4o-mini 호출.
* **정확도:** 할루시네이션 방지를 위한 **RAG** + 실제 장소 선조회 후 좌표 주입.
* **최적화:** 프롬프트 엔지니어링(추천 개수·지역·JSON 출력 규칙) 적용.

### 🔎 RAG 파이프라인 (PDF 지식 검색)

문화유산 PDF 자료를 임베딩해 Supabase(pgvector)에 저장하고, 질문 시 유사 청크를 검색해 답변 근거로 활용합니다.

**1) 적재 (오프라인) — `ingest_pdf.py`**
```
PDF → 페이지별 텍스트 추출(pypdf)
    → 청킹 (RecursiveCharacterTextSplitter, chunk_size 500 / overlap 50)
    → 임베딩 (text-embedding-3-small, 1536차원, 20개씩 배치)
    → Supabase 저장 (pdf_documents 메타 + pdf_chunks 벡터)
실행: python ingest_pdf.py <PDF경로>   (이미 적재된 파일명은 자동 스킵)
```

**2) 검색 (실시간) — `/ask` 호출 시 `clients.search_similar_chunks()`**
```
질문 임베딩 → Supabase RPC match_chunks (코사인 유사도 top 5)
           → 검색된 청크를 GPT 시스템 프롬프트에 근거로 삽입 → 답변 생성
```

---

## 🔌 API 엔드포인트

| Method | Path | 설명 |
|--------|------|------|
| POST | `/ask` | GPT 채팅 (텍스트/이미지, 장소 목록 포함) |
| POST | `/signup` | 이메일 회원가입 |
| POST | `/login` | 이메일 로그인 |
| POST | `/auth/google` | Google 토큰 검증 로그인 |
| POST | `/tts` | 텍스트 → MP3 음성 변환 |
| GET | `/sessions/{user_id}` | 세션 목록 |
| GET | `/session/{session_id}` | 세션 대화 내용 |
| PATCH | `/session/{session_id}` | 세션 이름 변경 |
| DELETE | `/session/{session_id}` | 세션 삭제 |
| POST | `/find-password/check` | 비밀번호 찾기 이메일 확인 |
| POST | `/reset-password` | 비밀번호 재설정 |

---

## 🗄️ 데이터베이스 설계 (Supabase / PostgreSQL)

### 1. `users` — 사용자
| 컬럼 | 설명 |
|------|------|
| `id` | PK |
| `email` | 이메일 (고유) |
| `name` | 이름 (이메일 앞부분 자동 사용) |
| `password_hash` | SHA-256 해시 비밀번호 |

### 2. `chat_logs` — 채팅 기록
| 컬럼 | 설명 |
|------|------|
| `id` | PK |
| `user_id` | FK → users |
| `session_id` | 세션 식별자 |
| `session_title` | 세션 제목 |
| `user_message` | 사용자 입력 |
| `bot_response` | 챗봇 응답 |
| `response_type` | 응답 유형(텍스트/이미지 등) |
| `image_base64` | 첨부 이미지 (Base64) |
| `created_at` | 생성 시각 |

### 3. `pdf_documents` — RAG 적재 문서 메타
| 컬럼 | 설명 |
|------|------|
| `id` | PK |
| `file_name` | 적재한 PDF 파일명 (중복 적재 방지 키) |

### 4. `pdf_chunks` — RAG 청크 + 임베딩 (pgvector)
| 컬럼 | 설명 |
|------|------|
| `id` | PK |
| `document_id` | FK → pdf_documents |
| `content` | 청크 텍스트 |
| `embedding` | 1536차원 벡터 (text-embedding-3-small) |
| `page_number` | 원본 페이지 번호 |

> 유사도 검색은 Supabase RPC `match_chunks(query_embedding, match_count)` 함수로 수행 (코사인 유사도).

### 5. `session_summaries` — 대화 히스토리 누적 요약 (토큰 절약용)
| 컬럼 | 설명 |
|------|------|
| `session_id` | PK, `chat_logs.session_id` 와 동일 |
| `summary` | 오래된 대화의 누적 요약문 (GPT 생성) |
| `covered_count` | 이미 요약에 반영된 오래된 턴 수 (재요약 방지) |
| `updated_at` | 갱신 시각 |

> `/ask`에서 로그인 세션의 턴이 20개를 넘으면 오래된 대화를 GPT로 1회 요약해 여기에 저장·재사용한다. `chat_logs` 원본은 그대로 보존되며, 이 테이블은 GPT에 보내는 맥락을 줄여 입력 토큰을 절약하는 용도다. (생성 SQL: 백엔드 `Data/session_summaries.sql`)

---

## 🏗️ 시스템 아키텍처

<img src="docs/screenshots/architecture.png" width="720" alt="Android 앱, 서버, 외부 서비스 사이의 흐름을 나타낸 시스템 구조도">

1. **질문** — 텍스트·음성·사진으로 입력
2. **장소 조회** — 맛집·박물관·궁궐 등 위치 질문이면 앱이 Google Places에서 실제 장소와 좌표를 먼저 조회 (일반 질문은 생략)
3. **자료 검색** — 질문과 비슷한 문화유산 자료 5개를 Supabase(pgvector)에서 검색 (RAG)
4. **답변 생성** — 조회한 장소와 검색한 자료를 근거로 GPT-4o-mini가 답변 작성
5. **답변 · 지도** — 채팅 답변과 음성(TTS) 제공, 추천 장소는 Naver 지도에 마커로 표시

서버는 AWS EC2에서 nginx와 FastAPI로 실행

```
[Android 앱]
  Retrofit/OkHttp ──HTTP──▶ [FastAPI 서버 (AWS EC2)]
                                 ├─ OpenAI GPT-4o-mini (채팅/이미지)
                                 ├─ OpenAI TTS (tts-1)
                                 ├─ Google OAuth (ID 토큰 검증)
                                 └─ Supabase (PostgreSQL)
  Naver Maps SDK ─────────▶ 지도 렌더링
  Google Places API ──────▶ 실제 장소·좌표 조회
```

* **API 서버:** FastAPI로 챗봇 로직·인증·Supabase 연동 처리.
* **클라이언트 통신:** Retrofit2 + OkHttp로 서버 요청/수신.
* **TTS 흐름:** Android(OkHttp) → FastAPI `/tts` → OpenAI TTS → MP3 → Android 재생.
* **음성 입력:** Android `SpeechRecognizer` → 텍스트 변환 → 채팅 입력.

---

## 🛠️ 빌드 및 실행

### 요구 사항
- Android Studio (AGP 호환 버전)
- minSdk 35 / targetSdk 36 / compileSdk 36, **Java 11**

### 서버 주소 설정
`app/build.gradle`의 `BuildConfig.BASE_URL` 로 관리됩니다.
- 기본값: `http://15.165.117.153/guidance/` (AWS EC2)
- 에뮬레이터: `ApiClient.java`가 런타임에 자동 감지하여 `http://10.0.2.2:8000/` (로컬 PC 서버) 사용

### 필요한 키 (각 SDK 설정에 등록)
- Naver Maps Client ID
- Google Places API Key
- Google Sign-In OAuth Client ID
- (이메일 인증) Gmail 발신 계정 + **앱 비밀번호** — `EmailSender.java`

### 백엔드 (`C:\LLM_Project\Guidance_Project`)

**필요 환경변수 (`.env`)** — Git에 커밋 금지
```
OPENAI_API_KEY=...
SUPABASE_URL=...
SUPABASE_SERVICE_ROLE_KEY=...
GOOGLE_CLIENT_ID=...
```

**의존성 설치 & 실행** — venv는 상위 디렉터리(`C:\LLM_Project\venv`)에 위치
```bash
# 가상환경 활성화 (Windows)
C:\LLM_Project\venv\Scripts\activate
pip install -r requirements.txt

# 로컬 실행 (에뮬레이터가 10.0.2.2:8000 으로 접속)
uvicorn main:app --host 0.0.0.0 --port 8000

# RAG용 PDF 적재
python ingest_pdf.py ./Data/PDF/<파일>.pdf
```

**운영 서버 (AWS EC2)**
- 호스트: `15.165.117.153` (서울 리전), nginx 리버스 프록시 → 내부 포트 8000
- **systemd 서비스 `guidance`** 로 구동 (재부팅 자동 시작 + 크래시 자동 복구)
```bash
sudo systemctl restart guidance     # 재배포 후 재시작
sudo systemctl status guidance      # 상태 확인
sudo journalctl -u guidance -f      # 실시간 로그
```

---

## 🛠️ 향후 개선 필요점
* **CRUD 완성도 향상:** 채팅/세션은 CRUD 구현 완료. 그 외 영역의 D(삭제) 기능 보강 예정.
* **보안(앱):** `EmailSender`의 발신 계정·앱 비밀번호가 코드에 하드코딩되어 있어 분리(BuildConfig/환경변수) 필요.
* **이메일 인증 서버화:** 현재 클라이언트 메모리 검증 방식 → 서버 발급/검증으로 이전 검토.
* **비밀번호 해싱(백엔드):** 현재 SHA-256 단순 해시 → bcrypt/argon2 + salt 적용 권장.
* **CORS:** 현재 `allow_origins=["*"]` 전체 허용 → 운영 시 실제 앱 도메인으로 제한 권장.

---

## 📅 개발 로그
* **2026-05-13:** 새로운 아이디어 도출 및 개발 프로세스 정의
* **2026-05-18:** 맵로직 개선, 코드 병합
* **2026-05-20:** 구글 로그인, 이메일 인증, Supabase DB 생성·연동, OpenAI API 연동, 챗 저장 로직, 게스트 로그인, 회원가입 로직 및 DB 저장 구현
* **2026-05-21:** 햄버거 메뉴 구현, 로그아웃, 설정 구현, RAG 기술 구현
* **2026-05-22:** 앱 로고 수정, 채팅 CRUD, 모든 컴포넌트 위치 조정 및 반응형 UI 구현
* **2026-06-16:** README 문서화 정비, 챗봇 응답 언어 ↔ 앱 설정 언어 연동(앱·백엔드 수정 후 EC2 배포·검증), 백엔드 GitHub 사본 병합
* **(미커밋)** 패키지명 `guidance_project` → `guidanceproject` 전면 리네임, UI 전면 개편(신규 로고·아이콘·말풍선·레이아웃), 다국어 4종(`values-ko/ja/zh/ru`)·반응형(`sw360dp/sw480dp`)·다크테마(`values-night`) 리소스 추가 — 작업 트리에만 존재(마지막 커밋 2026-05-13 이후)
* **(미커밋, 2026-06-16)** 기능 보강 6종:
  ① 위치 기반 질의 시 지도 버튼 무조건 표시(폴백 JSON, `buildFallbackPlacesJson`/`callBackendAsk` 오버로드)
  ② 사진 '번역' 버튼 추가(메뉴·안내판·문화유산, 설정 언어로 번역 — `sendImageMessage` 프롬프트 오버로드, `ic_language`)
  ③ 맛집 제외 필터(상호명·카테고리 기반, `resolveExclusions`/`isExcluded`)
  ④ 답변 JSON·코드펜스 제거 개선(`cleanDisplay`)
  ⑤ 게스트 로그인 시 드로어 라벨 '로그아웃'→'로그인'
  ⑥ TTS 재생/정지 아이콘 토글(`ic_stop`), 사용자 가이드 버튼(`ic_help`, 5개 언어 안내) — 신규 문자열 전부 한·영·일·중·러 반영
* **(미커밋, 2026-06-16)** 대화 히스토리 압축으로 OpenAI 토큰 절약:
  - 백엔드: 로그인 세션 20턴 초과 시 오래된 대화를 GPT로 누적 요약(`clients.summarize_history`)해 `session_summaries`에 저장·재사용, `/ask`가 DB 기반 히스토리 재구성(`main.build_managed_history`). 새 테이블 `session_summaries` 추가 → **EC2 배포·검증 완료**
  - 앱: 로그인 사용자는 백엔드가 DB로 히스토리를 재구성하므로 `ChattingActivity`에서 `history` 전송을 생략(게스트만 전송) — 불필요한 네트워크 전송 제거
  - 원본 대화(`chat_logs`)·이미지는 그대로 보존되어 히스토리 열람에는 영향 없음
