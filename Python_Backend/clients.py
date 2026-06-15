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


def search_similar_chunks(query: str, top_k: int = 5) -> list[dict]:
    """질문을 임베딩해 pdf_chunks에서 코사인 유사도 상위 top_k개 청크를 반환."""
    response = openai_client.embeddings.create(model=EMBED_MODEL, input=query)
    query_vector = response.data[0].embedding

    result = supabase.rpc(
        "match_chunks",
        {"query_embedding": query_vector, "match_count": top_k},
    ).execute()

    return result.data  # [{"id": ..., "content": ..., "page_number": ..., "similarity": ...}, ...]
