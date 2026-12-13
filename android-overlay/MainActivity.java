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
    private BridgeServer bridgeServer;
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
        title.setText("TAMY CAMERA CONNECTOR V0.2");
        title.setTextSize(22);
        root.addView(title);
        scan = new Button(this);
        scan.setText("TÌM THƯ VIỆN V360 PRO ĐÃ CÀI");
        scan.setOnClickListener(v -> startScan());
        root.addView(scan);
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
                    if (destroyed || bridgeServer != null) return;
                    bridgeServer = new BridgeServer(8766, this::setStatus);
                    bridgeServer.start();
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
        if (bridgeServer != null) bridgeServer.shutdown();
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

    interface StatusSink {
        void setStatus(String status);
    }

    static class BridgeServer extends Thread {
        private final int port;
        private final StatusSink statusSink;
        private volatile boolean running = true;
        private ServerSocket serverSocket;

        BridgeServer(int port, StatusSink statusSink) {
            super("v360-ppcs-bridge");
            this.port = port;
            this.statusSink = statusSink;
        }

        @Override
        public void run() {
            try {
                serverSocket = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
                statusSink.setStatus("THÀNH CÔNG: PPCS Bridge đang lắng nghe tại 127.0.0.1:" + port + "\nChưa kết nối camera.");
                while (running) {
                    Socket socket = serverSocket.accept();
                    new Thread(() -> handle(socket), "v360-ppcs-request").start();
                }
            } catch (Exception exception) {
                if (running) {
                    statusSink.setStatus("LỖI BRIDGE: " + exception);
                }
            }
        }

        void shutdown() {
            running = false;
            try {
                if (serverSocket != null) {
                    serverSocket.close();
                }
            } catch (Exception ignored) {
            }
        }

        private void handle(Socket socket) {
            try (Socket closeable = socket;
                 BufferedReader reader = new BufferedReader(new InputStreamReader(closeable.getInputStream(), StandardCharsets.UTF_8));
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(closeable.getOutputStream(), StandardCharsets.UTF_8))) {
                JSONObject request = new JSONObject(reader.readLine());
                JSONObject response = dispatch(request);
                writer.write(response.toString());
                writer.write("\n");
                writer.flush();
            } catch (Exception ignored) {
            }
        }

        private JSONObject dispatch(JSONObject request) {
            try {
                String op = request.getString("op");
                if ("init".equals(op)) {
                    return init(request);
                }
                if ("connect".equals(op)) {
                    return connect(request);
                }
                if ("check".equals(op)) {
                    return check(request);
                }
                if ("write".equals(op)) {
                    return write(request);
                }
                if ("read".equals(op)) {
                    return read(request);
                }
                if ("close".equals(op)) {
                    return close(request);
                }
                if ("api_info".equals(op)) {
                    return ok().put("version", PPCS_APIs.PPCS_GetAPIVersion()).put("info", PPCS_APIs.PPCS_GetAPIInformation());
                }
                return error("unknown op: " + op);
            } catch (Throwable exception) {
                return error(exception.toString());
            }
        }

        private JSONObject init(JSONObject request) throws Exception {
            String initKey = request.getString("init_key");
            if (!initKey.endsWith("\u0000")) {
                initKey += "\u0000";
            }
            int ret = PPCS_APIs.PPCS_Initialize(initKey.getBytes(StandardCharsets.UTF_8));
            if (ret < 0 && ret != -2) {
                return error("PPCS_Initialize failed: " + ret).put("ret", ret);
            }
            return ok().put("ret", ret);
        }

        private JSONObject connect(JSONObject request) throws Exception {
            String did = request.getString("did");
            byte connectMode = (byte) request.optInt("connect_mode", 126);
            int timeout = request.optInt("timeout", 0);
            String serverKey = request.optString("server_key", "");
            int session = serverKey.length() == 0
                    ? PPCS_APIs.PPCS_Connect(did, connectMode, timeout)
                    : PPCS_APIs.PPCS_ConnectByServer(did, connectMode, timeout, serverKey);
            if (session < 0) {
                return error("PPCS connect failed: " + session).put("ret", session);
            }
            st_PPCS_Session info = new st_PPCS_Session();
            int checkRet = PPCS_APIs.PPCS_Check(session, info);
            JSONObject response = ok().put("session", session).put("check_ret", checkRet);
            if (checkRet >= 0) {
                response.put("status", sessionInfo(info).put("ret", checkRet));
            }
            return response;
        }

        private JSONObject check(JSONObject request) throws Exception {
            int session = request.getInt("session");
            st_PPCS_Session info = new st_PPCS_Session();
            int ret = PPCS_APIs.PPCS_Check(session, info);
            if (ret < 0) {
                return error("PPCS_Check failed: " + ret).put("ret", ret);
            }
            JSONObject status = sessionInfo(info);
            status.put("ret", ret);
            return ok().put("status", status);
        }

        private JSONObject sessionInfo(st_PPCS_Session info) throws Exception {
            JSONObject status = new JSONObject();
            status.put("skt", info.getSkt());
            status.put("remote_ip", info.getRemoteIP());
            status.put("remote_port", info.getRemotePort());
            status.put("local_ip", info.getMyLocalIP());
            status.put("local_port", info.getMyLocalPort());
            status.put("wan_ip", info.getMyWanIP());
            status.put("wan_port", info.getMyWanPort());
            status.put("connect_time", info.getConnectTime());
            status.put("did", info.getDID());
            status.put("mode", info.getMode());
            return status;
        }

        private JSONObject write(JSONObject request) throws Exception {
            int session = request.getInt("session");
            byte channel = (byte) request.getInt("channel");
            byte[] data = Base64.decode(request.getString("data"), Base64.DEFAULT);
            int ret = PPCS_APIs.PPCS_Write(session, channel, data, data.length);
            if (ret < 0) {
                return error("PPCS_Write failed: " + ret).put("ret", ret);
            }
            return ok().put("written", ret);
        }

        private JSONObject read(JSONObject request) throws Exception {
            int session = request.getInt("session");
            byte channel = (byte) request.getInt("channel");
            int size = request.getInt("size");
            if (size < 0 || size > MAX_READ_SIZE) {
                return error("PPCS_Read size out of range: " + size).put("ret", -22);
            }
            int timeoutMs = request.optInt("timeout_ms", 10000);
            byte[] buffer = new byte[size];
            int[] actualSize = new int[]{size};
            int ret = PPCS_APIs.PPCS_Read(session, channel, buffer, actualSize, timeoutMs);
            if (ret < 0) {
                return error("PPCS_Read failed: " + ret).put("ret", ret);
            }
            int length = Math.max(0, Math.min(actualSize[0], buffer.length));
            byte[] actual = new byte[length];
            System.arraycopy(buffer, 0, actual, 0, length);
            return ok()
                    .put("ret", ret)
                    .put("data", Base64.encodeToString(actual, Base64.NO_WRAP));
        }

        private JSONObject close(JSONObject request) throws Exception {
            int session = request.getInt("session");
            int ret = PPCS_APIs.PPCS_Close(session);
            return ok().put("ret", ret);
        }

        private static JSONObject ok() throws Exception {
            return new JSONObject().put("ok", true);
        }

        private static JSONObject error(String message) {
            try {
                return new JSONObject().put("ok", false).put("error", message);
            } catch (Exception exception) {
                return new JSONObject();
            }
        }
    }
}
