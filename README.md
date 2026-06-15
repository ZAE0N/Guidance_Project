# Guidance_Project
2026 3rd year 1st semester Start-Up Project

# 🏛️ 한국 역사 투어 (Korean History Tour)

네이버 맵 API와 AI 챗봇을 결합한 테마 집중형 역사 가이드 서비스입니다.  
기존의 API 호출 위주 기능을 개선하여 챗봇의 역할을 강화하고, RAG 기술을 통해 정보의 정확도를 높였습니다.

---

## 📑 목차
1. [기존 문제점 및 개선 방향](#-기존-문제점-및-개선-방향)
2. [UI 구성](#-ui-구성)
3. [기능 명세](#-기능-명세)
4. [챗봇 및 기술 스택](#-챗봇-및-기술-스택)
5. [데이터베이스 설계](#-데이터베이스-설계)
6. [시스템 아키텍처](#-시스템-아키텍처)
7. [향후 개선 필요점](#-향후-개선-필요점)
8. [피드백 날짜](#-피드백-날짜)

---

## 🚀 기존 문제점 및 개선 방향
* **기존 문제점:** 네이버 맵 API를 부르는 기능이 대부분이어서 챗봇의 기능 약화
* **개선:** 네이버 맵 API를 그대로 사용하며, 챗봇의 기능을 할 수 있도록 테마를 집중시키고, 할루시네이션을 극복하기 위한 알고리즘 도입

---

## 🎨 UI 구성

### 🔐 로그인 및 인증
* **로그인:** 간단한 로고와 이름 포함. ID와 비밀번호 입력 필드 제공. 하단에 '비밀번호 찾기' 및 '회원가입' 기능 배치.
* **추가 기능:** 구글 로그인 및 비회원 로그인 기능 포함.
* **회원가입:** 이메일 인증 방식(인증번호 5분 만료). 사용 언어 선택 기능 제공(챗봇 발화 언어 결정).
* **비밀번호 찾기:** 이메일 인증 후 비밀번호 변경 창으로 전환.
* **비밀번호 수정:** 새 비밀번호 입력 및 확인 후 로그인 페이지로 이동.

### 📱 메인 서비스 화면
* **사전선택 화면 (김민식 의견):** 메인 채팅 진입 전 분야, 종류, 주차여부, 기타 등 항목 선택 화면 제공.
* **메인 채팅 화면:** 챗봇과 사용자의 대화 인터페이스. 프롬프트 엔지니어링을 통해 입력에 따른 지도 표기 기능 포함.
* **지도 화면:** 메인 채팅에서 지도 선택 시 전환. 선택된 설정에 따른 위치 표시 및 스크롤 UI 제공.

---

## ⚙️ 기능 명세 (Functionalities)
`*` 표시: 필수 기능 / CRUD: 각 권한별 표기

| 구분 | 주요 기능 | 상세 내용 |
| :--- | :--- | :--- |
| **로그인** | ID/PW 확인*, 구글 로그인 | 사용자 인증 처리 |
| **회원가입** | 이메일 형식/중복(PK)*, 인증 확인*, PW 유효성/일치* | **DB - CR** |
| **PW 찾기** | 이메일 형식 확인, 인증 확인* | 인증 프로세스 |
| **PW 수정** | PW 유효성/일치 검사* | **DB - RU** |
| **사전선택** | 분야별 리스트 변경*, 건너뛰기* | **DB - C** |
| **메인 채팅** | 채팅 표기*, 챗봇 연동(Python)*, 지도 연동* | **DB - CRU** |
| **지도 화면** | 네이버 맵 API 연동*, 마커 표시*, 채팅 UI 구현* | **DB - RU** |

---

## 🤖 챗봇 및 기술 스택
### Tech Stack
![Python](https://img.shields.io/badge/Python-3776AB?style=for-the-badge&logo=python&logoColor=white)
![Android Studio](https://img.shields.io/badge/Android%20Studio-3DDC84?style=for-the-badge&logo=android-studio&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-005571?style=for-the-badge&logo=fastapi)
![Supabase](https://img.shields.io/badge/Supabase-3ECF8E?style=for-the-badge&logo=supabase&logoColor=white)

### 챗봇 연동 상세
* **엔진:** Python 기반 챗봇 로직 구현.
* **정확도:** 할루시네이션(Hallucination) 방지를 위한 **RAG(Retrieval-Augmented Generation)** 기술 도입.
* **최적화:** 프롬프트 엔지니어링 적용.
* **구조:** 분야에 따른 함수 호출(현재 2개 함수 생성 예정, 추후 개선).

---

## 🗄️ 데이터베이스 설계 (DB)
**Supabase** 이용 (Python 호환성 최적화)

### 1. 사용자 테이블 (Account Table - AT)
* `email` (PK): 이메일 형식 (또는 String)
* `password`: String
* `language`: String

### 2. 채팅 기록 테이블 (Chat History Table - CHT)
* `chatHistory`: String
* `email` (FK, AT): 사용자 연결 외래키

---

## 🔌 시스템 아키텍처
### Python 파일과 Android Studio 연결
1.  **API 서버:** FastAPI 라이브러리를 사용하여 서버 구축. 챗봇 로직 및 Supabase 연동 처리.
2.  **클라이언트 통신:** OkHttp와 Retrofit 라이브러리를 이용하여 서버에 데이터 요청 및 수신.
3.  **TTS-STT:** Android (OkHttp)  →  FastAPI 서버  →  OpenAI TTS API → FastAPI 서버 → Android (OkHttp)
*(연결 상세 방식은 추가 조사 진행 중)*

---

## 🛠️ 향후 개선 필요점
* **CRUD 완성도 향상:** 현재 CRU 기능 위주로 구성됨. D를 담당하는 전용 페이지 또는 기능을 새로 추가할 예정.

## 📅 피드백 날짜
* **2026-05-13:** 새로운 아이디어 도출 및 개발 프로세스 정의
* **2026-05-18:** 맵로직 개선, 코드 병합
* **2026-05-20:** 구글 로그인, 이메일 인증, Superbase로 DB 생성, DB 연동, Open API 연동, 챗 저장 로직 구현, 게스트 로그인, 회원가입 로직 및 DB 저장 구현
* **2026-05-21:** 햄버거 메뉴 구현, 로그아웃, 세팅 구현, RAG 기술 구현
* **2026-05-22:** 앱 로고 수정, 채팅 CRUD, 모든 컴포넌트 위치 조정 및 반응형 UI 구현
