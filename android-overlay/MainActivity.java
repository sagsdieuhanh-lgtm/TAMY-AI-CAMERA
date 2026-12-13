package com.v360pro.camcar.bridge;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.os.Process;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.widget.TextView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.view.WindowManager;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import com.p2p.pppp_api.PPCS_APIs;
import com.p2p.pppp_api.st_PPCS_Session;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final int MAX_READ_SIZE = 8 * 1024 * 1024;
    private static final long MAX_LIB = 32L * 1024 * 1024;
    private static final String VENDOR_PACKAGE = "com.dayunlinks.cloudbirds";
    private static final String LIB = "libPPCS_API.so";
    private android.widget.EditText didField;
    private android.widget.Spinner modeField;
    private Button connectButton;
    private volatile boolean sdkReady;
    private TextView statusView;
    private Button scan;
    private ScrollView scroll;
    private final StringBuilder report = new StringBuilder();
    private volatile boolean destroyed;
    private volatile boolean nativeAttempted;

    @Override
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 32, 28, 20);
        TextView title = new TextView(this);
        title.setText("TAMY CAMERA CONNECTOR V0.3");
        title.setTextSize(22);
        root.addView(title);
        scan = new Button(this);
        scan.setText("TÌM THƯ VIỆN V360 PRO ĐÃ CÀI");
        scan.setOnClickListener(v -> startScan());
        root.addView(scan);
        didField = new android.widget.EditText(this);
        didField.setSingleLine(true);
        didField.setHint("ID / DID camera của anh (không phải IP)");
        didField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        root.addView(didField);
        modeField = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> modes = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new String[]{"Mode 1 — tham chiếu", "Mode 126 — lựa chọn khác"});
        modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        modeField.setAdapter(modes);
        root.addView(modeField);
        connectButton = new Button(this);
        connectButton.setText("KIỂM TRA KẾT NỐI PPCS");
        connectButton.setEnabled(false);
        connectButton.setOnClickListener(v -> testConnection());
        root.addView(connectButton);
        Button copy = new Button(this);
        copy.setText("SAO CHÉP NHẬT KÝ");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("TAMY diagnostic", report.toString()));
            android.widget.Toast.makeText(this, "Đã sao chép nhật ký", android.widget.Toast.LENGTH_SHORT).show();
        });
        root.addView(copy);
        scroll = new ScrollView(this);
        statusView = new TextView(this);
        statusView.setTextSize(15);
        statusView.setTextIsSelectable(true);
        scroll.addView(statusView);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        setStatus("Android " + Build.VERSION.RELEASE + " | ABI: " + Arrays.toString(Build.SUPPORTED_ABIS));
        setStatus("Bấm nút tìm thư viện. Không cần xuất APK thủ công. Chỉ đọc ứng dụng V360 Pro đã cài; không gửi dữ liệu đi.");
    }

    private void startScan() {
        if (nativeAttempted) {
            setStatus("Đã thử nạp thư viện trong phiên này. Nếu cần thử lại, buộc dừng TAMY rồi mở lại.");
            return;
        }
        scan.setEnabled(false);
        setStatus("Đang tìm V360 Pro...");
        new Thread(() -> {
            try {
                ApplicationInfo info = getPackageManager().getApplicationInfo(VENDOR_PACKAGE, 0);
                setStatus("Đã tìm thấy V360 Pro.");
                String[] abis = Process.is64Bit() ? Build.SUPPORTED_64_BIT_ABIS : Build.SUPPORTED_32_BIT_ABIS;
                if (abis.length == 0) throw new IOException("Không xác định được ABI của tiến trình.");
                File dir = new File(getFilesDir(), "ppcs-v02");
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Không tạo được thư mục riêng.");
                File target = new File(dir, LIB);
                File temp = new File(dir, LIB + ".tmp");
                if (temp.exists() && !temp.delete()) throw new IOException("Không xóa được tệp tạm.");
                List<String> paths = new ArrayList<>();
                paths.add(info.sourceDir);
                if (info.splitSourceDirs != null) paths.addAll(Arrays.asList(info.splitSourceDirs));
                boolean found = false;
                for (String abi : abis) {
                    for (String path : paths) {
                        if (path == null) continue;
                        setStatus("Kiểm tra " + new File(path).getName() + " / " + abi);
                        try (ZipFile zip = new ZipFile(path)) {
                            ZipEntry entry = zip.getEntry("lib/" + abi + "/" + LIB);
                            if (entry == null) continue;
                            try (InputStream input = zip.getInputStream(entry)) { copyBounded(input, temp); }
                            found = true;
                            break;
                        } catch (IOException e) {
                            if (temp.exists()) temp.delete();
                            setStatus("Không đọc được APK này: " + e.getClass().getSimpleName() + ": " + e.getMessage());
                        }
                    }
                    if (found) break;
                }
                if (!found && info.nativeLibraryDir != null) {
                    File direct = new File(info.nativeLibraryDir, LIB);
                    setStatus("Kiểm tra thư mục native đã cài.");
                    if (direct.isFile() && direct.canRead()) {
                        try (InputStream input = new FileInputStream(direct)) { copyBounded(input, temp); }
                        found = true;
                    }
                }
                if (!found) throw new IOException("Không tìm thấy " + LIB + " trong base APK, split APK hoặc thư mục native. Có thể V360 Pro dùng tên thư viện hoặc ABI khác.");
                if (target.exists() && !target.delete()) throw new IOException("Không thay được thư viện cũ.");
                if (!temp.renameTo(target)) throw new IOException("Không lưu được thư viện.");
                setStatus("Tìm thấy thư viện: " + target.length() + " byte. Đang nạp JNI...");
                nativeAttempted = true;
                System.setProperty("sentinela.ppcs.library", target.getAbsolutePath());
                Class.forName("com.p2p.pppp_api.PPCS_APIs", true, getClassLoader());
                setStatus("Nạp JNI thành công. Đang kiểm tra hàm SDK...");
                int version = PPCS_APIs.PPCS_GetAPIVersion();
                setStatus("SDK PPCS phản hồi: 0x" + Integer.toHexString(version));
                runOnUiThread(() -> {
                    if (destroyed) return;
                    sdkReady = true;
                    connectButton.setEnabled(true);
                    setStatus("SDK SẴN SÀNG. Nhập DID camera của anh rồi bấm KIỂM TRA KẾT NỐI PPCS.");
                });
            } catch (Throwable error) {
                setStatus("LỖI: " + error.getClass().getSimpleName() + ": " + error.getMessage());
                Throwable cause = error.getCause();
                if (cause != null) setStatus("Nguyên nhân: " + cause);
                setStatus("Sao chép nhật ký hoặc chụp màn hình để kiểm tra.");
            } finally {
                runOnUiThread(() -> { if (!destroyed) scan.setEnabled(!nativeAttempted); });
            }
        }, "tamy-sdk-diagnostic").start();
    }

    private void testConnection() {
        if (!sdkReady) return;
        final String did = didField.getText().toString().trim();
        if (did.isEmpty() || did.length() > 128 || did.matches(".*\\s.*") || did.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
            setStatus("Nhập đúng DID/ID thiết bị, không nhập địa chỉ IP.");
            return;
        }
        final byte mode = (byte)(modeField.getSelectedItemPosition() == 0 ? 1 : 126);
        connectButton.setEnabled(false);
        didField.setEnabled(false);
        modeField.setEnabled(false);
        setStatus("Bắt đầu kiểm tra PPCS (mode " + (mode & 255) + "). Giữ Internet cho camera. DID không ghi vào nhật ký.");
        new Thread(() -> {
            int session = -1;
            boolean initialized = false;
            try {
                int init = PPCS_APIs.PPCS_Initialize((TamyPpcsConfig.INIT + "\u0000").getBytes(StandardCharsets.UTF_8));
                setStatus("PPCS_Initialize: " + init);
                if (init < 0 && init != -2) return;
                initialized = true;
                String key = TamyPpcsConfig.serverKey(did);
                setStatus("Đang thiết lập phiên PPCS...");
                session = PPCS_APIs.PPCS_ConnectByServer(did, mode, 0, key);
                if (session < 0) {
                    setStatus("PPCS_ConnectByServer lỗi: " + session);
                    return;
                }
                setStatus("Đã nhận session PPCS. Kiểm tra trạng thái...");
                st_PPCS_Session info = new st_PPCS_Session();
                int check = PPCS_APIs.PPCS_Check(session, info);
                setStatus("PPCS_Check: " + check);
                if (check >= 0) {
                    setStatus("THÀNH CÔNG: phiên truyền tải PPCS hoạt động. Mode trả về: " + info.getMode() + ". Chưa xác thực camera, chưa nhận video/âm thanh.");
                } else {
                    setStatus("Phiên chưa được xác nhận hoạt động.");
                }
            } catch (Throwable e) {
                setStatus("LỖI SDK: " + e.getClass().getSimpleName() + ". Không ghi dữ liệu định danh vào log.");
            } finally {
                if (session >= 0) {
                    try { setStatus("Đóng phiên thử: " + PPCS_APIs.PPCS_Close(session)); }
                    catch (Throwable e) { setStatus("Không đóng được phiên thử."); }
                }
                if (initialized) {
                    try { PPCS_APIs.PPCS_DeInitialize(); }
                    catch (Throwable e) { setStatus("Không giải phóng được SDK."); }
                }
                runOnUiThread(() -> {
                    if (destroyed) return;
                    connectButton.setEnabled(true);
                    didField.setEnabled(true);
                    modeField.setEnabled(true);
                });
            }
        }, "tamy-ppcs-test").start();
    }

    private static void copyBounded(InputStream input, File target) throws IOException {
        try (FileOutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[16384];
            int n;
            long size = 0;
            while ((n = input.read(buffer)) != -1) {
                size += n;
                if (size > MAX_LIB) throw new IOException("Thư viện vượt giới hạn 32 MB.");
                out.write(buffer, 0, n);
            }
            if (size < 4096) throw new IOException("Thư viện quá nhỏ.");
        }
        try (FileInputStream in = new FileInputStream(target)) {
            if (in.read() != 0x7f || in.read() != 'E' || in.read() != 'L' || in.read() != 'F')
                throw new IOException("Không phải thư viện ELF.");
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        super.onDestroy();
    }

    private void setStatus(String status) {
        runOnUiThread(() -> {
            if (destroyed) return;
            report.append(status).append("\n\n");
            statusView.setText(report.toString());
            scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

}
