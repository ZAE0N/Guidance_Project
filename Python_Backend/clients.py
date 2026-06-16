from openai import OpenAI
from supabase import create_client, Client
from google.oauth2 import id_token
from google.auth.transport import requests as g_requests
from dotenv import load_dotenv
import os

load_dotenv(dotenv_path=os.path.join(os.path.dirname(__file__), '.env'))

# OpenAI
openai_client = OpenAI(api_key=os.getenv('OPENAI_API_KEY'))

# Supabase
supabase: Client = create_client(
    os.getenv('SUPABASE_URL'),
    os.getenv('SUPABASE_SERVICE_ROLE_KEY'),
)

# Google OAuth
GOOGLE_CLIENT_ID = os.getenv('GOOGLE_CLIENT_ID')

EMBED_MODEL = "text-embedding-3-small"


def verify_google_token(token: str) -> dict:
    """Android에서 받은 Google ID 토큰을 검증하고 유저 정보를 반환."""
    info = id_token.verify_oauth2_token(
        token,
        g_requests.Request(),
        GOOGLE_CLIENT_ID,
    )
    return info  # {"sub": "...", "email": "...", "name": "...", ...}


SUMMARY_MODEL = "gpt-4o-mini"


def summarize_history(prior_summary: str, turns: list[dict]) -> str:
    """오래된 대화 턴들을 한 문단 요약으로 압축한다.

    prior_summary가 있으면 그 위에 누적 갱신한다. 이후 /ask에서 매 턴
    원문 20개를 재전송하지 않고 이 요약만 보내므로 입력 토큰이 절약된다.
    turns: [{"user": "...", "bot": "..."}, ...]
    """
    blocks = []
    if prior_summary:
        blocks.append(f"[지금까지의 요약]\n{prior_summary}")
    for t in turns:
        blocks.append(f"사용자: {t['user']}\n길라잡이: {t['bot']}")
    joined = "\n\n".join(blocks)

    resp = openai_client.chat.completions.create(
        model=SUMMARY_MODEL,
        temperature=0.2,
        messages=[
            {"role": "system", "content": (
                "다음 대화를 한국어로 간결하게 요약하세요. "
                "사용자가 무엇을 물었는지, 어떤 정보를 안내했는지 핵심만 담되, "
                "이미 추천·안내한 '장소 이름'은 하나도 빠짐없이 그대로 보존하세요 "
                "(이후 중복 추천 방지에 쓰입니다). 7문장 이내, 군더더기 없이."
            )},
            {"role": "user", "content": joined},
        ],
    )
    return resp.choices[0].message.content.strip()


def search_similar_chunks(query: str, top_k: int = 5) -> list[dict]:
    """질문을 임베딩해 pdf_chunks에서 코사인 유사도 상위 top_k개 청크를 반환."""
    response = openai_client.embeddings.create(model=EMBED_MODEL, input=query)
    query_vector = response.data[0].embedding

    result = supabase.rpc(
        "match_chunks",
        {"query_embedding": query_vector, "match_count": top_k},
    ).execute()

    return result.data  # [{"id": ..., "content": ..., "page_number": ..., "similarity": ...}, ...]
