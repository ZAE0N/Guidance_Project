package com.inhatc.guidanceproject;

import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface TtsController {
        void speak(String text, int position);
        void stop();
        boolean isSpeaking(int position);
    }

    public interface OnMapClickListener {
        void onMapClick(String gptJson);
    }

    private final List<ChatMessage>  messages;
    private final TtsController      ttsController;
    private final OnMapClickListener mapClickListener;

    public ChatAdapter(List<ChatMessage> messages, TtsController ttsController,
                       OnMapClickListener mapClickListener) {
        this.messages         = messages;
        this.ttsController    = ttsController;
        this.mapClickListener = mapClickListener;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == ChatMessage.TYPE_USER) {
            return new UserViewHolder(inflater.inflate(R.layout.item_chat_user, parent, false));
        } else {
            return new AiViewHolder(inflater.inflate(R.layout.item_chat_ai, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatMessage message = messages.get(position);
        if (holder instanceof UserViewHolder) {
            ((UserViewHolder) holder).bind(message);
        } else {
            ((AiViewHolder) holder).bind(message, position, ttsController, mapClickListener);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    // ─── User ViewHolder ───────────────────────────────────────────────────────
    static class UserViewHolder extends RecyclerView.ViewHolder {
        private final TextView  tvMessage;
        private final ImageView ivImage;

        UserViewHolder(@NonNull View v) {
            super(v);
            tvMessage = v.findViewById(R.id.tvMessageText);
            ivImage   = v.findViewById(R.id.ivMessageImage);
        }

        void bind(ChatMessage message) {
            if (message.hasImage()) {
                ivImage.setVisibility(View.VISIBLE);
                ivImage.setImageURI(Uri.parse(message.getImageUri()));
                if (!message.getText().isEmpty()) {
                    tvMessage.setVisibility(View.VISIBLE);
                    tvMessage.setText(message.getText());
                } else {
                    tvMessage.setVisibility(View.GONE);
                }
            } else {
                ivImage.setVisibility(View.GONE);
                tvMessage.setVisibility(View.VISIBLE);
                tvMessage.setText(message.getText());
            }
        }
    }

    // ─── AI ViewHolder ─────────────────────────────────────────────────────────
    static class AiViewHolder extends RecyclerView.ViewHolder {
        private final TextView    tvMessage;
        private final ImageButton btnTts;
        private final android.widget.Button btnShowMap;

        AiViewHolder(@NonNull View v) {
            super(v);
            tvMessage  = v.findViewById(R.id.tvMessageText);
            btnTts     = v.findViewById(R.id.btnTts);
            btnShowMap = v.findViewById(R.id.btnShowMap);
        }

        void bind(ChatMessage message, int position, TtsController tts,
                  OnMapClickListener mapListener) {
            String text = message.getText();
            tvMessage.setText(text);

            // 로딩 메시지("...")는 버튼 전체 숨김
            if ("...".equals(text)) {
                btnTts.setVisibility(View.GONE);
                btnShowMap.setVisibility(View.GONE);
                return;
            }
            btnTts.setVisibility(View.VISIBLE);
            updateTtsIcon(tts.isSpeaking(position));
            btnTts.setOnClickListener(v -> {
                if (tts.isSpeaking(position)) tts.stop();
                else tts.speak(text, position);
            });

            // 지도 버튼: gptJson 있을 때만 표시
            if (message.hasMapData() && mapListener != null) {
                btnShowMap.setVisibility(View.VISIBLE);
                btnShowMap.setOnClickListener(v -> mapListener.onMapClick(message.getGptJson()));
            } else {
                btnShowMap.setVisibility(View.GONE);
            }
        }

        void updateTtsIcon(boolean playing) {
            // 재생 중에는 정지 아이콘, 그 외엔 스피커(재생) 아이콘으로 전환
            btnTts.setImageResource(playing ? R.drawable.ic_stop : R.drawable.ic_volume_up);
            int color = playing
                    ? BaseActivity.themeColor(btnTts.getContext(), androidx.appcompat.R.attr.colorPrimary)
                    : ContextCompat.getColor(btnTts.getContext(), R.color.textSecondary);
            btnTts.setColorFilter(color);
        }
    }
}

