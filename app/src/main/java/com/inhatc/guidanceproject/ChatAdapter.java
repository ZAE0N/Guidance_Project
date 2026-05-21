package com.inhatc.guidanceproject;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    public interface OnMapClickListener {
        void onMapClick(String gptJson);
    }

    private final List<ChatMessage> messageList;
    private final OnMapClickListener mapClickListener;

    public ChatAdapter(List<ChatMessage> messageList, OnMapClickListener listener) {
        this.messageList = messageList;
        this.mapClickListener = listener;
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        ChatMessage message = messageList.get(position);
        holder.bind(message, mapClickListener);
    }

    @Override
    public int getItemCount() { return messageList.size(); }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage;
        Button btnMap;

        ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tvChatMessage);
            btnMap    = itemView.findViewById(R.id.btnShowMap);
        }

        void bind(ChatMessage message, OnMapClickListener listener) {
            tvMessage.setText(message.getContent());

            if (message.isUser()) {
                // 사용자 말풍선: 오른쪽 정렬
                itemView.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                tvMessage.setBackgroundResource(R.drawable.bg_bubble_user);
                btnMap.setVisibility(View.GONE);
            } else {
                // AI 말풍선: 왼쪽 정렬
                itemView.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                tvMessage.setBackgroundResource(R.drawable.bg_bubble_ai);

                // 지도 버튼: JSON 있을 때만 표시
                if (message.getGptJson() != null) {
                    btnMap.setVisibility(View.VISIBLE);
                    btnMap.setOnClickListener(v -> listener.onMapClick(message.getGptJson()));
                } else {
                    btnMap.setVisibility(View.GONE);
                }
            }
        }
    }
}