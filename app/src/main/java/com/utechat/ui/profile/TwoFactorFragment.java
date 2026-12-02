package com.utechat.ui.profile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.*;
import androidx.annotation.*;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.utechat.R;
import com.utechat.databinding.DialogTwoFactorDisableBinding;
import com.utechat.databinding.DialogTwoFactorPasswordBinding;
import com.utechat.databinding.FragmentTwoFactorBinding;
import com.utechat.ui.auth.AuthErrors;

/**
 * Bật/tắt 2FA TOTP (F-05, F-06): mật khẩu, QR + khoá bí mật, nhập thử mã, mã dự phòng.
 * Hành động nhạy cảm (lấy mã dự phòng mới, tắt 2FA) nằm trong hộp thoại xác nhận để màn chính gọn, không lặp ô mật khẩu.
 */
public class TwoFactorFragment extends Fragment {
    private FragmentTwoFactorBinding binding;
    private TwoFactorViewModel viewModel;
    // Hộp thoại xác nhận đang mở (lấy mã mới / tắt 2FA); phải đóng khi Fragment bị huỷ để không còn đè lên màn kế tiếp.
    private AlertDialog activeDialog;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentTwoFactorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        viewModel = new ViewModelProvider(this, TwoFactorViewModel.FACTORY).get(TwoFactorViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnRetry.setOnClickListener(v -> load());
        binding.btnSetup.setOnClickListener(v -> setup());
        binding.btnEnable.setOnClickListener(v -> enable());
        binding.btnCopyCodes.setOnClickListener(v -> copyCodes());
        binding.btnCodesDone.setOnClickListener(v -> viewModel.codesSaved());
        binding.btnCopyKey.setOnClickListener(v -> copyKey());
        binding.rowBackup.setOnClickListener(v -> confirmRegenerateCodes());
        binding.btnDisableOpen.setOnClickListener(v -> confirmDisable());
        viewModel.getStep().observe(getViewLifecycleOwner(), this::render);
        // Chỉ hỏi server khi chưa có trạng thái; xoay màn hình giữa chừng không làm mất bước đang làm.
        TwoFactorViewModel.Step s = viewModel.getStep().getValue();
        if (s == TwoFactorViewModel.Step.LOADING || s == TwoFactorViewModel.Step.ERROR) load();
    }

    private void load() { viewModel.load().observe(getViewLifecycleOwner(), r -> { }); }

    private void render(TwoFactorViewModel.Step step) {
        boolean stepChanged = viewModel.consumeStepChanged(step); // false khi chỉ xoay màn hình: giữ nguyên nội dung đang nhập.
        // Chỉ khi chuyển sang bước khác mới xoá mật khẩu/mã đã gõ; xoay màn hình (cùng bước) giữ nguyên để không mất dữ liệu đang nhập.
        if (stepChanged) {
            binding.etSetupPassword.setText("");
            binding.etEnableCode.setText("");
        }
        binding.progress.setVisibility(step == TwoFactorViewModel.Step.LOADING ? View.VISIBLE : View.GONE);
        binding.secError.setVisibility(step == TwoFactorViewModel.Step.ERROR ? View.VISIBLE : View.GONE);
        binding.secOff.setVisibility(step == TwoFactorViewModel.Step.OFF ? View.VISIBLE : View.GONE);
        binding.secSetup.setVisibility(step == TwoFactorViewModel.Step.SETUP ? View.VISIBLE : View.GONE);
        binding.secCodes.setVisibility(step == TwoFactorViewModel.Step.CODES ? View.VISIBLE : View.GONE);
        binding.secOn.setVisibility(step == TwoFactorViewModel.Step.ON ? View.VISIBLE : View.GONE);
        if (step == TwoFactorViewModel.Step.SETUP && viewModel.getSetup() != null) {
            binding.tvSecret.setText(viewModel.getSetup().secret);
            binding.ivQr.setImageBitmap(qr(viewModel.getSetup().otpauthUri));
        } else if (step == TwoFactorViewModel.Step.CODES && viewModel.getBackupCodes() != null) {
            binding.tvCodes.setText(pairCodes(viewModel.getBackupCodes()));
        } else {
            if (step == TwoFactorViewModel.Step.ON) showBackupRemaining();
            // Rời khỏi bước nhạy cảm thì xoá sạch khoá, mã và các ô đã nhập; xoay màn hình (cùng một bước) thì KHÔNG xoá,
            // để mật khẩu người dùng đang gõ không bị mất (hệ thống tự khôi phục nội dung ô nhập).
            binding.tvSecret.setText("");
            binding.ivQr.setImageDrawable(null);
            binding.tvCodes.setText("");
        }
    }

    /** Hiện "Còn N/8 mã"; còn <= 2 mã thì đổi sang màu lỗi để nhắc người dùng lấy bộ mới. */
    private void showBackupRemaining() {
        int left = viewModel.getBackupCodesRemaining();
        binding.tvBackupRemaining.setText(getString(R.string.profile_two_factor_backup_remaining, left));
        // Sắp hết (<= 2 mã) dùng đỏ ute_error, còn lại dùng chữ phụ của app (đều có biến thể sáng/tối).
        int color = left <= 2 ? R.color.ute_error : R.color.ute_text_secondary;
        binding.tvBackupRemaining.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), color));
    }

    /** Ghép các mã thành từng cặp trên một dòng (hai cột) để bộ 8 mã gọn trong 4 dòng, dễ chép tay. */
    private static String pairCodes(java.util.List<String> codes) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < codes.size(); i += 2) {
            if (i > 0) sb.append('\n');
            sb.append(codes.get(i));
            if (i + 1 < codes.size()) sb.append("   ").append(codes.get(i + 1));
        }
        return sb.toString();
    }

    /** Mã QR đen trên nền trắng (ứng dụng xác thực cần tương phản cao, kể cả ở chế độ tối). Lỗi mã hoá thì không hiện QR, người dùng vẫn nhập khoá tay được. */
    @Nullable private static Bitmap qr(String text) {
        try {
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 512, 512);
            int[] px = new int[m.getWidth() * m.getHeight()];
            for (int y = 0; y < m.getHeight(); y++)
                for (int x = 0; x < m.getWidth(); x++) px[y * m.getWidth() + x] = m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
            return Bitmap.createBitmap(px, m.getWidth(), m.getHeight(), Bitmap.Config.ARGB_8888);
        } catch (WriterException e) {
            return null;
        }
    }

    private void setup() {
        String password = String.valueOf(binding.etSetupPassword.getText()); // Giữ nguyên, không log.
        binding.tilSetupPassword.setError(password.isEmpty() ? getString(R.string.auth_error_password_required) : null);
        if (password.isEmpty()) return;
        binding.btnSetup.setEnabled(false);
        viewModel.setup(password).observe(getViewLifecycleOwner(), r -> {
            binding.btnSetup.setEnabled(true);
            if (r.isSuccess()) return;
            if ("BAD_CREDENTIALS".equals(r.errorCode)) binding.tilSetupPassword.setError(getString(R.string.profile_error_current_password));
            else if ("TWO_FACTOR_ALREADY_ENABLED".equals(r.errorCode)) load();
            else Snackbar.make(binding.getRoot(), AuthErrors.message(r.errorCode), Snackbar.LENGTH_LONG).show();
        });
    }

    private void enable() {
        String code = String.valueOf(binding.etEnableCode.getText()).trim();
        binding.tilEnableCode.setError(code.length() == 6 ? null : getString(R.string.auth_error_code_invalid));
        if (code.length() != 6) return;
        binding.btnEnable.setEnabled(false);
        viewModel.enable(code).observe(getViewLifecycleOwner(), r -> {
            binding.btnEnable.setEnabled(true);
            if (!r.isSuccess()) {
                if ("CODE_INVALID".equals(r.errorCode)) binding.tilEnableCode.setError(getString(R.string.auth_error_code_invalid));
                else Snackbar.make(binding.getRoot(), AuthErrors.message(r.errorCode), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void copyCodes() {
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        // Sao chép mỗi mã một dòng (không phải dạng hai cột đang hiển thị) để dán ra ghi chú dễ dùng.
        cm.setPrimaryClip(ClipData.newPlainText("backup-codes", String.join("\n", viewModel.getBackupCodes())));
        Snackbar.make(binding.getRoot(), R.string.profile_two_factor_copied, Snackbar.LENGTH_SHORT).show();
    }

    /** Sao chép khoá bí mật để dán vào ứng dụng xác thực khi không quét được QR. */
    private void copyKey() {
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("totp-key", binding.tvSecret.getText()));
        Snackbar.make(binding.getRoot(), R.string.profile_two_factor_key_copied, Snackbar.LENGTH_SHORT).show();
    }

    /** Lấy bộ mã dự phòng mới: hộp thoại hỏi lại mật khẩu; thành công thì ViewModel chuyển sang bước CODES hiện bộ mới một lần. */
    private void confirmRegenerateCodes() {
        DialogTwoFactorPasswordBinding form = DialogTwoFactorPasswordBinding.inflate(getLayoutInflater());
        AlertDialog dialog = activeDialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_two_factor_backup_dialog_title).setMessage(R.string.profile_two_factor_backup_dialog_message)
                .setView(form.getRoot()).setNegativeButton(R.string.profile_cancel, null)
                .setPositiveButton(R.string.profile_two_factor_backup_dialog_confirm, null).show();
        // Gán lại listener để sai mật khẩu thì báo lỗi ngay trong hộp thoại mà không đóng nó.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = String.valueOf(form.etPassword.getText()); // Giữ nguyên, không log.
            if (password.isEmpty()) { form.tilPassword.setError(getString(R.string.auth_error_password_required)); return; }
            v.setEnabled(false); // Chặn bấm hai lần khi đang gửi.
            viewModel.regenerateBackupCodes(password).observe(getViewLifecycleOwner(), r -> {
                v.setEnabled(true);
                if (r.isSuccess()) { dialog.dismiss(); return; } // Bước CODES tự hiện nhờ observer của step.
                if ("BAD_CREDENTIALS".equals(r.errorCode)) form.tilPassword.setError(getString(R.string.profile_error_current_password));
                else if ("TWO_FACTOR_NOT_ENABLED".equals(r.errorCode)) { dialog.dismiss(); load(); } // 2FA đã tắt nơi khác.
                else form.tilPassword.setError(getString(AuthErrors.message(r.errorCode)));
            });
        });
    }

    /** Tắt 2FA (F-06): hộp thoại kiểu nguy hiểm, cần mật khẩu và một mã (TOTP hoặc dự phòng). */
    private void confirmDisable() {
        DialogTwoFactorDisableBinding form = DialogTwoFactorDisableBinding.inflate(getLayoutInflater());
        AlertDialog dialog = activeDialog = new MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_UTEChat_Dialog_Destructive)
                .setTitle(R.string.profile_two_factor_disable_title).setMessage(R.string.profile_two_factor_disable_message)
                .setView(form.getRoot()).setNegativeButton(R.string.profile_cancel, null)
                .setPositiveButton(R.string.profile_two_factor_disable, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = String.valueOf(form.etPassword.getText());
            String code = String.valueOf(form.etCode.getText()).trim();
            form.tilPassword.setError(password.isEmpty() ? getString(R.string.auth_error_password_required) : null);
            form.tilCode.setError(code.isEmpty() ? getString(R.string.auth_error_code_invalid) : null);
            if (password.isEmpty() || code.isEmpty()) return;
            v.setEnabled(false);
            viewModel.disable(password, code).observe(getViewLifecycleOwner(), r -> {
                v.setEnabled(true);
                if (r.isSuccess()) {
                    dialog.dismiss();
                    Snackbar.make(binding.getRoot(), R.string.profile_two_factor_disabled, Snackbar.LENGTH_SHORT).show();
                } else if ("BAD_CREDENTIALS".equals(r.errorCode)) {
                    form.tilPassword.setError(getString(R.string.profile_error_current_password));
                } else if ("CODE_INVALID".equals(r.errorCode)) {
                    form.tilCode.setError(getString(R.string.auth_error_code_invalid));
                } else {
                    form.tilCode.setError(getString(AuthErrors.message(r.errorCode)));
                }
            });
        });
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        if (activeDialog != null) { activeDialog.dismiss(); activeDialog = null; } // Tránh hộp thoại mồ côi.
        binding = null;
    }
}
