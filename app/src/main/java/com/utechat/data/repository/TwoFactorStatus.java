package com.utechat.data.repository;

/** Trạng thái 2FA lấy từ server: đang bật hay tắt và (khi bật) còn bao nhiêu mã dự phòng chưa dùng. */
public final class TwoFactorStatus {
    public final boolean enabled;
    // Số mã dự phòng chưa dùng; server trả 0 khi 2FA tắt. Dùng để nhắc người dùng tạo bộ mới khi sắp hết.
    public final int backupCodesRemaining;

    public TwoFactorStatus(boolean enabled, int backupCodesRemaining) {
        this.enabled = enabled;
        this.backupCodesRemaining = backupCodesRemaining;
    }
}
