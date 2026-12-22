package com.utechat.ui.common;

import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestManager;
import com.bumptech.glide.request.target.CustomViewTarget;
import com.bumptech.glide.request.transition.Transition;
import com.utechat.BuildConfig;
import com.utechat.R;
import com.utechat.data.remote.api.ApiClient;
import java.io.File;

/** Vẽ ảnh đại diện tròn lên chính ô chữ cái đầu; chưa có ảnh hoặc tải lỗi thì giữ chữ cái đầu. */
public final class Avatars {
    private Avatars() { }

    public static void bind(@NonNull TextView view, @Nullable String initials, @Nullable String url) {
        bind(view, initials, url, null);
    }

    /** icon: biểu tượng nhóm nằm đè lên ô, chỉ hiện khi không có ảnh. */
    public static void bind(@NonNull TextView view, @Nullable String initials, @Nullable String url, @Nullable View icon) {
        RequestManager glide = Glide.with(view.getContext().getApplicationContext());
        glide.clear(view); // Ô tái sử dụng: hủy ảnh của hàng trước để không hiện nhầm người.
        view.setText(initials);
        view.setBackgroundResource(R.drawable.bg_avatar);
        if (icon != null) icon.setVisibility(View.VISIBLE);
        Object model = model(url);
        if (model == null) return;
        glide.load(model).circleCrop().into(new CustomViewTarget<TextView, Drawable>(view) {
            @Override public void onResourceReady(@NonNull Drawable photo, @Nullable Transition<? super Drawable> t) {
                view.setText("");
                view.setBackground(photo);
                if (icon != null) icon.setVisibility(View.GONE);
            }
            @Override public void onLoadFailed(@Nullable Drawable error) { }
            @Override protected void onResourceCleared(@Nullable Drawable placeholder) {
                // Glide sắp thu hồi bitmap nên không được giữ lại làm nền.
                view.setBackgroundResource(R.drawable.bg_avatar);
            }
        });
    }

    @Nullable private static Object model(@Nullable String url) {
        if (url == null || url.isBlank()) return null;
        if (BuildConfig.USE_FAKE_DATA) return new File(url);
        try {
            return ApiClient.resolveBackendMediaUrl(BuildConfig.BACKEND_BASE_URL, url.trim());
        } catch (IllegalArgumentException e) {
            return null; // Chỉ tải ảnh từ server của app, không theo URL lạ.
        }
    }
}
