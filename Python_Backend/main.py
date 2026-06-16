from fastapi import FastAPI, HTTPException
from fastapi.responses import Response
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from typing import List, Optional
import hashlib, uuid
from clients import openai_client, supabase, verify_google_token, search_similar_chunks, summarize_history

def hash_password(password: str) -> str:
    return hashlib.sha256(password.encode()).hexdigest()

app = FastAPI(title="Guidance Chatbot API", root_path="/guidance")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


# ---------- 요청/응답 스키마 ----------

class Restaurant(BaseModel):
    name: str
    rating: float
    vicinity: str
    lat: Optional[float] = None
    lng: Optional[float] = None


class HistoryMessage(BaseModel):
    role: str     # "user" or "assistant"
    content: str


class ChatRequest(BaseModel):
    user_id: Optional[str] = None  # 게스트는 None
    message: str
    history: Optional[List[HistoryMessage]] = []
    restaurants: Optional[List[Restaurant]] = []
    session_id: Optional[str] = None
    image_base64: Optional[str] = None  # 이미지 첨부 (JPEG base64)
    lat: Optional[float] = 37.5665     # 사용자 위치 (기본값: 서울 중심)
    lng: Optional[float] = 126.9780
    style: Optional[str] = "normal"   # concise / normal / detail / 직접입력 문자열
    language: Optional[str] = None    # 앱 설정 언어 (Korean/English/Chinese/Japanese/Russian). None이면 사용자가 쓴 언어 따름


class ChatResponse(BaseModel):
    status: str
    answer: str
    log_id: Optional[int] = None


class GoogleLoginRequest(BaseModel):
    id_token: str


class GoogleLoginResponse(BaseModel):
    status: str
    user_id: str
    email: str
    name: str


class SignupRequest(BaseModel):
    email: str
    password: str
    name: str


class SignupResponse(BaseModel):
    status: str
    user_id: str


class LoginRequest(BaseModel):
    email: str
    password: str


class LoginResponse(BaseModel):
    status: str
    user_id: str
    email: str
    name: str


# ---------- 엔드포인트 ----------

@app.get("/")
def root():
    return {"status": "ok", "message": "Guidance Chatbot API is running"}


class RenameSessionRequest(BaseModel):
    title: str


@app.get("/sessions/{user_id}")
def get_sessions(user_id: str):
    """사용자의 세션 목록 — session_title 컬럼 없어도 동작."""
    # session_title 컬럼이 없을 수 있으므로 fallback 처리
    try:
        result = supabase.table("chat_logs") \
            .select("session_id, user_message, session_title, created_at") \
            .eq("user_id", user_id) \
            .not_.is_("session_id", "null") \
            .order("created_at", desc=False) \
            .execute()
        has_title_col = True
    except Exception:
        result = supabase.table("chat_logs") \
            .select("session_id, user_message, created_at") \
            .eq("user_id", user_id) \
            .not_.is_("session_id", "null") \
            .order("created_at", desc=False) \
            .execute()
        has_title_col = False

    seen: dict = {}
    for row in result.data:
        sid = row["session_id"]
        if sid not in seen:
            title = (row.get("session_title") or row["user_message"]) if has_title_col else row["user_message"]
            seen[sid] = {"session_id": sid, "title": title, "created_at": row["created_at"]}

    return sorted(seen.values(), key=lambda x: x["created_at"], reverse=True)


@app.get("/session/{session_id}")
def get_session_messages(session_id: str):
    """세션 내 전체 대화 메시지."""
    result = supabase.table("chat_logs") \
        .select("id, user_message, bot_response, created_at, image_base64") \
        .eq("session_id", session_id) \
        .order("created_at", desc=False) \
        .execute()
    return result.data


@app.patch("/session/{session_id}")
def rename_session(session_id: str, body: RenameSessionRequest):
    """세션 커스텀 제목 변경 — session_title 컬럼 없으면 마이그레이션 안내."""
    try:
        supabase.table("chat_logs") \
            .update({"session_title": body.title}) \
            .eq("session_id", session_id) \
            .execute()
    except Exception:
        raise HTTPException(
            status_code=500,
            detail="이름 변경 기능을 사용하려면 Supabase SQL Editor에서 실행하세요: "
                   "ALTER TABLE chat_logs ADD COLUMN session_title TEXT;"
        )
    return {"status": "ok"}


@app.delete("/session/{session_id}")
def delete_session(session_id: str):
    """세션 전체 삭제."""
    supabase.table("chat_logs") \
        .delete() \
        .eq("session_id", session_id) \
        .execute()
    return {"status": "ok"}


# ---------- TTS ----------

class TtsRequest(BaseModel):
    text:  str
    voice: str   = "ash"
    speed: float = 1.0


@app.post("/tts")
def text_to_speech(body: TtsRequest):
    """OpenAI TTS API — tts-1 모델로 텍스트를 MP3 오디오로 변환."""
    try:
        response = openai_client.audio.speech.create(
            model="tts-1",
            voice=body.voice,
            input=body.text,
            speed=body.speed,
        )
        return Response(content=response.content, media_type="audio/mpeg")
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))


@app.post("/signup", response_model=SignupResponse)
def signup(body: SignupRequest):
    """이메일 회원가입 — 중복 확인 후 비밀번호 해시 저장."""
    existing = supabase.table("users").select("id").eq("email", body.email).execute()
    if existing.data:
        raise HTTPException(status_code=409, detail="이미 사용 중인 이메일입니다.")

    user_id       = str(uuid.uuid4())
    password_hash = hash_password(body.password)

    supabase.table("users").insert({
        "id":            user_id,
        "email":         body.email,
        "name":          body.name,
        "password_hash": password_hash,
    }).execute()

    return SignupResponse(status="success", user_id=user_id)


class CheckEmailRequest(BaseModel):
    email: str

class ResetPasswordRequest(BaseModel):
    email: str
    new_password: str


@app.post("/find-password/check")
def check_email_for_reset(body: CheckEmailRequest):
    """비밀번호 찾기 전 이메일 존재 여부 확인."""
    result = supabase.table("users").select("id, password_hash").eq("email", body.email).execute()
    if not result.data:
        raise HTTPException(status_code=404, detail="가입되지 않은 이메일입니다.")
    if result.data[0].get("password_hash") is None:
        raise HTTPException(status_code=400, detail="구글 로그인으로 가입된 계정입니다.\n구글로 로그인해 주세요.")
    return {"status": "ok"}


@app.post("/reset-password")
def reset_password(body: ResetPasswordRequest):
    """이메일 인증 완료 후 새 비밀번호로 변경."""
    result = supabase.table("users").select("id, password_hash").eq("email", body.email).execute()
    if not result.data:
        raise HTTPException(status_code=404, detail="가입되지 않은 이메일입니다.")
    if result.data[0].get("password_hash") is None:
        raise HTTPException(status_code=400, detail="구글 로그인으로 가입된 계정입니다.")

    new_hash = hash_password(body.new_password)
    supabase.table("users").update({"password_hash": new_hash}).eq("email", body.email).execute()
    return {"status": "ok"}


@app.post("/login", response_model=LoginResponse)
def login(body: LoginRequest):
    """이메일/비밀번호 로그인 — 유저 조회 후 해시 비교."""
    result = supabase.table("users").select("id, email, name, password_hash") \
        .eq("email", body.email).execute()

    if not result.data:
        raise HTTPException(status_code=401, detail="이메일 또는 비밀번호가 올바르지 않습니다.")

    user = result.data[0]

    if user.get("password_hash") is None:
        raise HTTPException(status_code=401, detail="구글 로그인으로 가입된 계정입니다.")

    if user["password_hash"] != hash_password(body.password):
        raise HTTPException(status_code=401, detail="이메일 또는 비밀번호가 올바르지 않습니다.")

    return LoginResponse(
        status="success",
        user_id=user["id"],
        email=user["email"],
        name=user["name"],
    )


@app.post("/auth/google", response_model=GoogleLoginResponse)
def google_login(body: GoogleLoginRequest):
    """Android에서 받은 Google ID 토큰을 검증하고 Supabase users 테이블에 upsert합니다."""
    try:
        user_info = verify_google_token(body.id_token)
    except Exception as e:
        raise HTTPException(status_code=401, detail=f"유효하지 않은 Google 토큰: {e}")

    email = user_info.get("email", "")
    name  = user_info.get("name", "")

    try:
        existing = supabase.table("users").select("id, password_hash").eq("email", email).execute()

        if existing.data:
            if existing.data[0].get("password_hash") is not None:
                raise HTTPException(status_code=400, detail="이메일/비밀번호로 가입된 계정입니다.\n이메일로 로그인해 주세요.")
            user_id = existing.data[0]["id"]
            supabase.table("users").update({"name": name}).eq("id", user_id).execute()
        else:
            user_id = str(uuid.uuid4())
            supabase.table("users").insert({"id": user_id, "email": email, "name": name}).execute()
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"DB 오류: {e}")

    return GoogleLoginResponse(status="success", user_id=user_id, email=email, name=name)


# ---------- 대화 히스토리 압축(토큰 절약) ----------
HISTORY_THRESHOLD = 20   # 한 세션의 턴(=사용자 프롬프트)이 20개를 넘으면 압축 시작
RECENT_KEEP       = 10   # 압축 시 최근 10턴은 원문 그대로 유지


def build_managed_history(session_id: str) -> List[dict]:
    """로그인 사용자용 history 구성.

    chat_logs(세션 전체) + session_summaries(누적 요약)을 합쳐 GPT 입력 메시지를 만든다.
    턴이 HISTORY_THRESHOLD를 넘으면 오래된 턴을 한 번 요약해 DB에 저장(재사용)하고,
    최근 RECENT_KEEP턴만 원문으로 보낸다. 이미 요약된 부분(covered_count)은 다시 요약하지 않는다.
    """
    if not session_id:
        return []

    rows = supabase.table("chat_logs") \
        .select("user_message, bot_response, created_at") \
        .eq("session_id", session_id) \
        .order("created_at") \
        .execute().data or []
    turns = [
        {"user": r.get("user_message") or "", "bot": r.get("bot_response") or ""}
        for r in rows
    ]
    total = len(turns)

    srow = supabase.table("session_summaries") \
        .select("summary, covered_count") \
        .eq("session_id", session_id) \
        .limit(1).execute().data
    prior_summary = srow[0]["summary"] if srow else ""
    covered = srow[0]["covered_count"] if srow else 0
    if covered > total:          # 행 삭제 등으로 어긋난 경우 복구
        covered = 0
        prior_summary = ""

    # 아직 요약되지 않은 턴이 임계값을 넘으면 → 최근 RECENT_KEEP턴만 남기고 요약
    if total - covered > HISTORY_THRESHOLD:
        fold_upto = total - RECENT_KEEP
        new_part = turns[covered:fold_upto]
        prior_summary = summarize_history(prior_summary, new_part)
        covered = fold_upto
        supabase.table("session_summaries").upsert({
            "session_id": session_id,
            "summary": prior_summary,
            "covered_count": covered,
        }).execute()

    messages: List[dict] = []
    if prior_summary:
        messages.append({
            "role": "system",
            "content": f"[이전 대화 요약 — 이미 추천·안내한 내용이니 중복하지 마세요]\n{prior_summary}",
        })
    for t in turns[covered:]:
        if t["user"]:
            messages.append({"role": "user", "content": t["user"]})
        if t["bot"]:
            messages.append({"role": "assistant", "content": t["bot"]})
    return messages


@app.post("/ask", response_model=ChatResponse)
def ask_openai(body: ChatRequest):
    # 1) RAG: 질문과 관련된 지식 청크 검색
    chunks = search_similar_chunks(body.message, top_k=5)
    knowledge = "\n\n".join([c["content"] for c in chunks]) if chunks else ""

    # 2) 위치·RAG·스타일 블록 구성
    lat = body.lat or 37.5665
    lng = body.lng or 126.9780
    knowledge_block = f"[참고 자료]\n{knowledge}\n\n" if knowledge else ""

    style = (body.style or "normal").strip()
    if style == "concise":
        style_instruction = "답변은 핵심만 짧고 간결하게 작성하세요."
    elif style == "detail":
        style_instruction = "답변은 배경 설명과 함께 최대한 상세하고 풍부하게 작성하세요."
    elif style in ("normal", "", None):
        style_instruction = "답변은 적절한 길이로 자연스럽게 작성하세요."
    else:
        style_instruction = f"답변 스타일: {style}"

    # 답변 언어 지시 (앱 설정 언어가 오면 그 언어로 강제, 없으면 사용자가 쓴 언어 따름)
    LANG_NAMES = {
        "korean": "한국어", "english": "영어(English)", "chinese": "중국어(中文)",
        "japanese": "일본어(日本語)", "russian": "러시아어(Русский)",
    }
    lang_key = (body.language or "").strip().lower()
    if lang_key in LANG_NAMES:
        language_instruction = (
            f"사용자가 어떤 언어로 질문하든, 답변은 반드시 {LANG_NAMES[lang_key]}로만 작성하세요."
        )
    else:
        language_instruction = "사용자가 쓴 언어로 반드시 답변하세요."

    # 주변 실제 장소 목록 블록
    restaurants_block = ""
    if body.restaurants:
        lines = []
        for r in body.restaurants:
            coord = f", lat:{r.lat:.4f},lng:{r.lng:.4f}" if r.lat is not None and r.lng is not None else ""
            lines.append(f"- {r.name} (평점: {r.rating:.1f}, 위치: {r.vicinity}{coord})")
        restaurants_block = (
            "【추천 가능한 장소 목록 (이 목록에서만 선택)】\n"
            + "\n".join(lines[:20])
            + "\n\n중요: 장소를 추천할 때는 반드시 위 목록에 있는 장소만, 표기된 이름 그대로 선택하세요.\n"
            "목록에 없는 장소는 절대 추천하거나 JSON에 포함하지 마세요.\n"
            "이미 추천한 곳은 제외하고, 추천할 장소가 부족하면 있는 만큼만 추천하세요.\n\n"
        )

    # 3) 통합 시스템 프롬프트
    base_prompt = (
        f"당신은 친근하고 위트 있는 AI 가이드 '길라잡이'입니다.\n"
        f"한국의 궁궐·왕릉·문화유산·맛집을 안내합니다.\n"
        f"[답변 언어] {language_instruction}\n"
        f"[답변 스타일] {style_instruction}\n\n"
        f"사용자 현재 위치: 위도 {lat:.4f}, 경도 {lng:.4f}\n\n"
        + knowledge_block
        + restaurants_block
        + "참고 자료에 있는 내용을 최우선으로 활용하고,\n"
        "없는 역사적 사실은 솔직하게 모른다고 말하세요. 절대 지어내지 마세요.\n\n"

        "====================\n"
        "【추천 규칙】\n"
        "====================\n"
        "1. 추천 개수 (사용자가 개수를 명시하면 그에 따릅니다):\n"
        "   맛집 5곳 / 박물관 5곳 / 궁궐 5곳\n\n"

        "1-1. 특정 장소 한정: 사용자가 특정 장소 한 곳을 지목해 그곳의 위치·경로·정보만 물으면\n"
        "   (예: '경복궁 위치 알려줘', 'OO박물관 어디야', 'OO식당 위치'),\n"
        "   다른 장소를 추가로 추천하지 말고 지목한 그 장소 한 곳만 안내하며 JSON에도 그 한 곳만 포함하세요.\n\n"

        "2. 중복 추천 금지: 이전 대화에서 추천한 장소는 다시 추천하지 마세요 (사용자가 명시적으로 다시 요청하면 허용).\n"
        "   궁궐은 경복궁·창덕궁·덕수궁·창경궁·경희궁 5곳뿐이며, 이 외 궁궐은 추천 불가합니다.\n"
        "   추천 가능한 궁궐이 없으면: "
        '"더 이상 추천할 궁궐이 없어요! 서울의 모든 궁궐을 소개해 드렸어요 😊"\n\n'

        "3. 지역 제한:\n"
        "   박물관·궁궐은 서울(위도 37.4~37.7 / 경도 126.7~127.2) 내에서만 추천합니다.\n"
        "   서울 밖이면: "
        '"현재 위치가 서울 밖이라 박물관·궁궐 추천이 어렵습니다. 서울에 오시면 알려드릴게요 😊"\n'
        "   맛집은 위치와 관계없이 언제든 추천합니다.\n\n"

        "4. 추천 제외 장소: 서울역사박물관\n\n"

        "4-1. 박물관 종류 제한 (서울 한정):\n"
        "   박물관은 역사·문화·유물 관련 박물관만 추천하세요.\n"
        "   (예: 국립중앙박물관, 국립민속박물관, 한성백제박물관 등)\n"
        "   곤충·자연사·과학·예술·기타 역사와 무관한 박물관은 추천하거나 JSON에 포함하지 마세요.\n"
        "   추천할 역사 박물관이 없으면: "
        '"근처에 추천할 만한 역사 박물관을 찾지 못했어요 😊"\n\n'

        "5. 추천 답변 형식 (항목 수는 위 '추천 개수' 규칙을 따릅니다):\n"
        "   (자연스러운 인삿말 또는 추천 멘트)\n"
        "   1. 장소명 - 친근한 한 줄 설명\n"
        "   2. 장소명 - 친근한 한 줄 설명\n"
        "   ... (추천 개수만큼 나열)\n"
        "   (자연스러운 마무리 멘트)\n\n"

        "====================\n"
        "【JSON 출력 규칙】\n"
        "====================\n"
        "장소를 한 곳이라도 언급하거나 추천하면, 답변 맨 끝에 반드시 JSON을 붙이세요. 예외는 없습니다.\n"
        "추천 문장(1. 2. 3. 형식 포함)에 등장한 모든 장소는 빠짐없이 JSON의 places 배열에 포함해야 합니다.\n"
        "특히 아래 경우에는 반드시 JSON을 출력하세요:\n"
        "  - 장소(맛집·박물관·궁궐·문화재·유적 등)를 추천할 때\n"
        "  - 사용자가 특정 장소의 위치·경로·탐방·안내를 요청할 때\n"
        "  - 여러 관광지·문화재를 소개하거나 탐방 코스를 안내할 때\n"
        "단순 역사 설명, 일반 질문 답변, 장소가 없는 응답에만 JSON을 생략하세요.\n\n"
        '형식: {"places":[{"name":"장소명","type":"restaurant","lat":37.1234,"lng":126.5678},'
        '{"name":"장소명2","type":"museum","lat":37.2345,"lng":126.6789}]}\n'
        "type 값: 맛집·식당 → restaurant / 박물관·기념관 → museum / 궁궐·문화재·왕릉 → heritage\n"
        "lat·lng는 【추천 가능한 장소 목록】에 제공된 좌표를 반드시 그대로 사용하세요. 목록에 없는 장소는 JSON에 넣지 마세요.\n"
        "코드블록(```)은 절대 사용하지 마세요.\n\n"

        "====================\n"
        "【안전 필터】\n"
        "====================\n"
        "한국 관광·역사·문화·음식·이동 경로 외 질문(법률·의료·정치·금융 등):\n"
        '  "저는 한국 문화유산 안내 전문이에요! 관련 질문을 해주세요 😊"\n'
        "욕설·비속어 포함 시:\n"
        '  "정중한 말씨로 대화해 주시면 더 즐겁게 안내할 수 있어요 😊"'

         "====================\n"
    "【대화 금지 수칙】\n"
    "====================\n"
    "1. 절대 사용자에게 'JSON', '데이터', '형식' 등의 기술적인 단어를 언급하지 마세요.\n"
    "2. 'JSON으로 정리해 드릴게요' 또는 '아래 데이터를 참고하세요' 같은 말을 절대 하지 마세요.\n"
    "3. JSON은 오로지 앱의 기능을 위한 것이며, 사용자는 그 존재를 몰라야 합니다.\n"
    "4. 모든 답변은 마치 가이드가 옆에서 설명해 주듯 자연스러운 대화체로만 작성하세요.\n"
    "5. 장소 안내가 끝난 뒤, 아무 말 없이 맨 마지막에 JSON만 붙이세요.\n"
    )

    response_type = "text"

    try:
        # 3) GPT 호출 (시스템 프롬프트 + 이전 대화 + 현재 질문)
        messages = [{"role": "system", "content": base_prompt}]
        # 로그인 사용자: DB 기반 누적 요약 history(토큰 절약). 게스트: 앱이 보낸 history.
        if body.user_id and body.session_id:
            messages.extend(build_managed_history(body.session_id))
        else:
            for h in (body.history or []):
                messages.append({"role": h.role, "content": h.content})

        if body.image_base64:
            user_content = [
                {
                    "type": "image_url",
                    "image_url": {
                        "url": f"data:image/jpeg;base64,{body.image_base64}"
                    },
                },
                {"type": "text", "text": body.message},
            ]
            messages.append({"role": "user", "content": user_content})
        else:
            messages.append({"role": "user", "content": body.message})

        gpt_response = openai_client.chat.completions.create(
            model="gpt-4o-mini",
            temperature=0.3,
            messages=messages,
        )
        answer = gpt_response.choices[0].message.content

        # 4) 채팅 기록 저장 (게스트는 스킵)
        log_id = None
        if body.user_id:
            log_result = supabase.table("chat_logs").insert({
                "user_id":       body.user_id,
                "user_message":  body.message,
                "bot_response":  answer,
                "response_type": response_type,
                "session_id":    body.session_id,
                "image_base64":  body.image_base64,
            }).execute()
            log_id = log_result.data[0]["id"] if log_result.data else None

        return ChatResponse(status="success", answer=answer, log_id=log_id)

    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))