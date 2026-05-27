package com.inhatc.guidanceproject;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class SessionAdapter extends RecyclerView.Adapter<SessionAdapter.ViewHolder> {

    public interface OnSessionClickListener {
        void onSessionClick(SessionItem item);
    }

    public interface OnSessionMenuListener {
        void onRename(SessionItem item);
        void onDelete(SessionItem item);
    }

    private final List<SessionItem> sessions;
    private final OnSessionClickListener clickListener;
    private final OnSessionMenuListener menuListener;

    public SessionAdapter(List<SessionItem> sessions,
                          OnSessionClickListener clickListener,
                          OnSessionMenuListener menuListener) {
        this.sessions      = sessions;
        this.clickListener = clickListener;
        this.menuListener  = menuListener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_session, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SessionItem item = sessions.get(position);
        holder.tvTitle.setText(item.title);

        holder.itemView.setOnClickListener(v -> clickListener.onSessionClick(item));

        holder.btnMore.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(v.getContext(), v);
            popup.getMenu().add(0, 0, 0, "이름 변경");
            popup.getMenu().add(0, 1, 1, "삭제");
            popup.setOnMenuItemClickListener(menuItem -> {
                if (menuItem.getItemId() == 0) {
                    menuListener.onRename(item);
                } else {
                    menuListener.onDelete(item);
                }
                return true;
            });
            popup.show();
        });
    }

    @Override
    public int getItemCount() {
        return sessions.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView    tvTitle;
        ImageButton btnMore;

        ViewHolder(View itemView) {
            super(itemView);
            tvTitle  = itemView.findViewById(R.id.tvSessionTitle);
            btnMore  = itemView.findViewById(R.id.btnSessionMore);
        }
    }
}

