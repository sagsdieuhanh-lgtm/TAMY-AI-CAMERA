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
    private android.widget.EditText passwordField, userField;
    private android.widget.CheckBox mediaField;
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
        title.setText("TAMY CAMERA CONNECTOR V0.5");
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
        passwordField = new android.widget.EditText(this);
        passwordField.setSingleLine(true);
        passwordField.setHint("Mật khẩu thiết bị (để trống nếu chưa đặt)");
        passwordField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passwordField.setSaveEnabled(false);
        didField.setSaveEnabled(false);
        root.addView(passwordField);
        userField = new android.widget.EditText(this);
        userField.setSingleLine(true);
        userField.setHint("User ID V360 Pro hoặc ID thiết bị");
        userField.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        userField.setSaveEnabled(false);
        root.addView(userField);
        mediaField = new android.widget.CheckBox(this);
        mediaField.setText("Thử nhận video / âm thanh sau xác thực");
        mediaField.setChecked(true);
        root.addView(mediaField);
        modeField = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> modes = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new String[]{"Mode 1 — tham chiếu", "Mode 126 — lựa chọn khác"});
        modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        modeField.setAdapter(modes);
        root.addView(modeField);
        connectButton = new Button(this);
        connectButton.setText("KIỂM TRA XÁC THỰC VÀ VIDEO");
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
                    setStatus("SDK SẴN SÀNG. Nhập DID và User ID. Chỉ nhập mật khẩu thiết bị nếu đã đặt. Không nhập mật khẩu tài khoản V360 Pro.");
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
        final byte[] password = passwordField.getText().toString().getBytes(StandardCharsets.UTF_8);
        if (password.length > 64) {
            Arrays.fill(password, (byte)0);
            setStatus("Mật khẩu thiết bị tối đa 64 byte UTF-8. Không phải mật khẩu tài khoản Cloud.");
            return;
        }
        final long userId;
        try {
            userId = Long.parseLong(userField.getText().toString().trim());
            if (userId < 0 || userId > 0xffffffffL) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            Arrays.fill(password, (byte)0);
            setStatus("Nhập User ID hợp lệ (0 đến 4294967295).");
            return;
        }
        final boolean testMedia = mediaField.isChecked();
        passwordField.setText("");
        final byte mode = (byte)(modeField.getSelectedItemPosition() == 0 ? 1 : 126);
        connectButton.setEnabled(false);
        didField.setEnabled(false);
        modeField.setEnabled(false);
        passwordField.setEnabled(false);
        userField.setEnabled(false);
        mediaField.setEnabled(false);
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
                    setStatus("THÀNH CÔNG: phiên truyền tải PPCS hoạt động. Mode trả về: " + info.getMode());
                    authenticateAndProbe(session, password, (int)userId, testMedia);
                } else {
                    setStatus("Phiên chưa được xác nhận hoạt động.");
                }
            } catch (Throwable e) {
                setStatus("LỖI SDK: " + e.getClass().getSimpleName() + ". Không ghi dữ liệu định danh vào log.");
            } finally {
                Arrays.fill(password, (byte)0);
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
                    passwordField.setEnabled(true);
                    userField.setEnabled(true);
                    mediaField.setEnabled(true);
                });
            }
        }, "tamy-ppcs-test").start();
    }

    // Read-only media probe using the MIT upstream protocol; no settings changes.
    private static java.nio.ByteBuffer le(byte[] data) {
        return java.nio.ByteBuffer.wrap(data).order(java.nio.ByteOrder.LITTLE_ENDIAN);
    }

    private void command(int session, int id, byte[] payload) throws IOException {
        byte[] frame = new byte[24 + payload.length];
        le(frame).putInt(0x76768888).putInt(payload.length).putInt(id).putInt(0).putInt(0).putInt(0).put(payload);
        try {
            int rc = PPCS_APIs.PPCS_Write(session, (byte)0, frame, frame.length);
            if (rc < 0) throw new IOException("PPCS_Write: " + rc);
        } finally {
            Arrays.fill(frame, (byte)0);
        }
    }

    private byte[] readExact(int session, int channel, int size, long deadline) throws IOException {
        if (size < 0 || size > 8 * 1024 * 1024) throw new IOException("Kích thước gói vượt giới hạn");
        byte[] out = new byte[size];
        int offset = 0;
        while (offset < size) {
            long left = deadline - android.os.SystemClock.elapsedRealtime();
            if (left <= 0) throw new IOException("Hết thời gian đọc kênh " + channel);
            byte[] buf = new byte[size - offset];
            int[] actual = {buf.length};
            int rc = PPCS_APIs.PPCS_Read(session, (byte)channel, buf, actual, (int)Math.min(left, 3000));
            if (actual[0] < 0 || actual[0] > buf.length) throw new IOException("Sai kích thước trả về");
            if (actual[0] > 0 && (rc >= 0 || rc == -3)) {
                System.arraycopy(buf, 0, out, offset, actual[0]);
                offset += actual[0];
            }
            if (rc < 0 && rc != -3) throw new IOException("PPCS_Read kênh " + channel + ": " + rc);
            if (rc == -3 && offset < size) throw new IOException("Hết thời gian đọc kênh " + channel);
            if (actual[0] == 0) throw new IOException("Không có dữ liệu kênh " + channel);
        }
        return out;
    }

    private byte[] response(int session, int expected) throws IOException {
        long deadline = android.os.SystemClock.elapsedRealtime() + 12000;
        byte[] h = readExact(session, 0, 24, deadline);
        java.nio.ByteBuffer b = le(h);
        int magic = b.getInt(), length = b.getInt(), id = b.getInt();
        setStatus("Phản hồi command 0x" + Integer.toHexString(id) + " | " + length + " byte");
        if (magic != 0x76768888 || length < 0 || length > 65536)
            throw new IOException("Header phản hồi chưa tương thích");
        if (id != expected && id != expected + 1) throw new IOException("Command phản hồi chưa xác định");
        return readExact(session, 0, length, deadline);
    }

    private void authenticateAndProbe(int session, byte[] password, int userId, boolean media) {
        boolean live = false;
        try {
            byte[] login = new byte[72];
            System.arraycopy(password, 0, login, 0, password.length);
            le(login).putInt(68, userId);
            setStatus(password.length == 0 ? "Đang gửi yêu cầu xác thực với trường mật khẩu rỗng (chỉ một lần theo thao tác của bạn)..." : "Đang xác thực bằng mật khẩu thiết bị đã nhập...");
            try { command(session, 0x10, login); }
            finally { Arrays.fill(login, (byte)0); Arrays.fill(password, (byte)0); }
            byte[] reply = response(session, 0x10);
            if (reply.length < 12) throw new IOException("Phản hồi login quá ngắn");
            int ret = reply.length < 16 ? le(reply).getInt(0) : (reply[4] & 255);
            setStatus("LOGIN ret: " + ret);
            if (ret != 0) {
                setStatus("Camera chưa chấp nhận xác thực. Không tiếp tục lấy media. Có thể cần thông tin cấp quyền chính thức từ V360 Pro; không thử tự động.");
                return;
            }
            setStatus("THÀNH CÔNG: camera trả mã xác thực 0 theo giao thức tham chiếu.");
            if (!media) return;
            byte[] start = new byte[20];
            le(start).putInt(1).putInt(2).putInt(0);
            command(session, 1, start);
            live = true;
            byte[] ack = response(session, 1);
            if (ack.length < 24) throw new IOException("Phản hồi LIVE_START quá ngắn");
            int off = ack.length < 28 ? 0 : 4;
            java.nio.ByteBuffer a = le(ack);
            int video = a.getInt(off), width = a.getInt(off+4), height = a.getInt(off+8), audio = a.getInt(off+12), result = a.getInt(off+16);
            setStatus("LIVE_START result: " + result + " | Video codec " + video + " | " + width + "x" + height + " | Audio codec " + audio);
            if (result != 0) return;
            int v = 0, aud = 0, other = 0;
            long bytes = 0;
            long deadline = android.os.SystemClock.elapsedRealtime() + 12000;
            for (int i=0; i<80 && android.os.SystemClock.elapsedRealtime()<deadline; i++) {
                byte[] h = readExact(session, 2, 32, deadline);
                java.nio.ByteBuffer b = le(h);
                int flag = b.getInt(), len = b.getInt();
                if (len < 0 || len > 8*1024*1024) throw new IOException("Header media chưa tương thích");
                byte[] payload = readExact(session, 2, len, deadline);
                bytes += payload.length;
                if (len > 0 && flag == 428216305) v++;
                else if (len > 0 && flag == 428216306) aud++;
                else other++;
                if (i == 0 || (i+1)%10 == 0 || (v>0 && aud>0)) setStatus("Media: video " + v + " | audio " + aud + " | khác " + other + " | " + bytes + " byte");
                if (v >= 5 && aud >= 1) break;
            }
            setStatus("KẾT QUẢ MEDIA: video " + v + " | audio " + aud + " | khác " + other + " | " + bytes + " byte. Chưa giải mã/phát trực tiếp.");
        } catch (IOException e) {
            setStatus("LỖI XÁC THỰC/MEDIA: " + e.getMessage());
        } finally {
            if (live) {
                try { command(session, 3, new byte[4]); }
                catch (Exception ignored) {}
            }
        }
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
