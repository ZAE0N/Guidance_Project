"""
PDF → 청킹 → 임베딩 → Supabase 적재 스크립트.
사용법: python ingest_pdf.py <PDF파일경로>
예시:  python ingest_pdf.py ./data/guide.pdf
"""

import sys
import os
from pypdf import PdfReader
from langchain_text_splitters import RecursiveCharacterTextSplitter
from clients import openai_client, supabase

CHUNK_SIZE    = 500   # 청크 최대 글자 수
CHUNK_OVERLAP = 50    # 청크 간 겹침 글자 수 (문맥 연결용)
EMBED_MODEL   = "text-embedding-3-small"  # 1536차원, 스키마 정의와 일치
BATCH_SIZE    = 20    # 임베딩 API 한 번에 보낼 청크 수


def extract_text_by_page(pdf_path: str) -> list[tuple[int, str]]:
    """PDF에서 페이지별 텍스트 추출. [(page_number, text), ...] 반환."""
    reader = PdfReader(pdf_path)
    pages = []
    for i, page in enumerate(reader.pages, start=1):
        text = page.extract_text() or ""
        text = text.strip()
        if text:
            pages.append((i, text))
    return pages


def chunk_pages(pages: list[tuple[int, str]]) -> list[dict]:
    """페이지 텍스트를 청킹. [{"content": str, "page_number": int}, ...] 반환."""
    splitter = RecursiveCharacterTextSplitter(
        chunk_size=CHUNK_SIZE,
        chunk_overlap=CHUNK_OVERLAP,
        separators=["\n\n", "\n", ".", " ", ""],
    )
    chunks = []
    for page_num, text in pages:
        for piece in splitter.split_text(text):
            piece = piece.strip()
            if piece:
                chunks.append({"content": piece, "page_number": page_num})
    return chunks


def embed_chunks(chunks: list[dict]) -> list[dict]:
    """OpenAI 임베딩 API 호출. 배치 단위로 처리해 속도 및 비용 절감."""
    texts = [c["content"] for c in chunks]
    embeddings = []

    for i in range(0, len(texts), BATCH_SIZE):
        batch = texts[i : i + BATCH_SIZE]
        response = openai_client.embeddings.create(model=EMBED_MODEL, input=batch)
        embeddings.extend([item.embedding for item in response.data])
        print(f"  임베딩 완료: {min(i + BATCH_SIZE, len(texts))} / {len(texts)}")

    for chunk, vector in zip(chunks, embeddings):
        chunk["embedding"] = vector

    return chunks


def save_to_supabase(file_name: str, chunks: list[dict]) -> None:
    """pdf_documents에 메타 저장 후 pdf_chunks에 벡터+텍스트 일괄 저장."""
    # 1) 문서 메타 저장
    doc_result = supabase.table("pdf_documents").insert({"file_name": file_name}).execute()
    document_id = doc_result.data[0]["id"]
    print(f"  문서 등록 완료 (document_id={document_id})")

    # 2) 청크 일괄 저장
    rows = [
        {
            "document_id": document_id,
            "content":     c["content"],
            "embedding":   c["embedding"],
            "page_number": c["page_number"],
        }
        for c in chunks
    ]
    supabase.table("pdf_chunks").insert(rows).execute()
    print(f"  청크 {len(rows)}개 저장 완료")


def is_already_ingested(file_name: str) -> bool:
    """pdf_documents 테이블에 같은 파일명이 있으면 True."""
    result = supabase.table("pdf_documents").select("id").eq("file_name", file_name).execute()
    return len(result.data) > 0


def ingest(pdf_path: str) -> None:
    if not os.path.exists(pdf_path):
        print(f"파일을 찾을 수 없습니다: {pdf_path}")
        sys.exit(1)

    file_name = os.path.basename(pdf_path)

    if is_already_ingested(file_name):
        print(f"[스킵] '{file_name}' 는 이미 적재되어 있습니다.")
        return

    print(f"\n[1/4] PDF 텍스트 추출 중: {file_name}")
    pages = extract_text_by_page(pdf_path)
    print(f"  추출된 페이지 수: {len(pages)}")

    print(f"\n[2/4] 청킹 중 (chunk_size={CHUNK_SIZE}) ...")
    chunks = chunk_pages(pages)
    print(f"  생성된 청크 수: {len(chunks)}")

    print(f"\n[3/4] 임베딩 변환 중 (모델: {EMBED_MODEL}) ...")
    chunks = embed_chunks(chunks)

    print(f"\n[4/4] Supabase 저장 중 ...")
    save_to_supabase(file_name, chunks)

    print(f"\n완료! '{file_name}' 적재 성공.")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("사용법: python ingest_pdf.py <PDF파일경로>")
        sys.exit(1)
    ingest(sys.argv[1])
