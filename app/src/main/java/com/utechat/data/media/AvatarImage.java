package com.utechat.data.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import com.utechat.data.remote.api.ApiClient;
import com.utechat.data.remote.api.MediaApi;
import com.utechat.data.remote.model.MediaDtos;
import com.utechat.di.Injection;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.UUID;
import java.util.function.Consumer;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;

/** Ảnh đại diện cá nhân và nhóm: cắt vuông ở giữa, thu về 512px rồi tải lên qua POST /media. */
public final class AvatarImage {
    private static final int SIZE = 512;

    private AvatarImage() { }

    /** Cắt ảnh trên luồng media; trả tệp JPEG tạm hoặc mã lỗi về main thread. */
    public static void prepare(@NonNull Context context, @NonNull Uri uri,
            @NonNull Consumer<File> onReady, @NonNull Consumer<String> onError) {
        Context app = context.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        Injection.getMediaIoExecutor().execute(() -> {
            try {
                File square = cropSquare(app, uri);
                main.post(() -> onReady.accept(square));
            } catch (MediaPreparationHelper.PrepareException e) {
                main.post(() -> onError.accept(e.code));
            }
        });
    }

    private static File cropSquare(Context app, Uri uri) throws MediaPreparationHelper.PrepareException {
        String id = UUID.randomUUID().toString();
        // prepareImage lo sẵn phần xoay EXIF, xóa GPS và giới hạn bộ nhớ khi giải mã.
        File full = new File(MediaPreparationHelper.prepareImage(app, uri, id).localPath);
        File out = new File(app.getCacheDir(), "avatar-" + id + ".jpg");
        try (OutputStream stream = new FileOutputStream(out)) {
            Bitmap source = BitmapFactory.decodeFile(full.getAbsolutePath());
            if (source == null) throw new MediaPreparationHelper.PrepareException("UNSUPPORTED_TYPE");
            Bitmap square = ThumbnailUtils.extractThumbnail(source, SIZE, SIZE, ThumbnailUtils.OPTIONS_RECYCLE_INPUT);
            square.compress(Bitmap.CompressFormat.JPEG, 85, stream);
            square.recycle();
            return out;
        } catch (IOException e) {
            throw new MediaPreparationHelper.PrepareException("IO_ERROR", e);
        } finally {
            full.delete();
        }
    }

    /** Lời gọi upload gắn đúng token của phiên hiện tại; thành công trả mediaUrl để PATCH hồ sơ hoặc nhóm. */
    @NonNull
    public static Call<MediaDtos.MediaUploadResponse> upload(@NonNull String token, @NonNull File jpeg) {
        return ApiClient.getMediaRetrofit().create(MediaApi.class).uploadMedia(
                "Bearer " + token,
                RequestBody.create(UUID.randomUUID().toString(), MediaType.parse("text/plain")),
                MultipartBody.Part.createFormData("kind", "IMAGE"),
                MultipartBody.Part.createFormData("file", "avatar.jpg",
                        RequestBody.create(jpeg, MediaType.parse("image/jpeg"))),
                null);
    }
}
