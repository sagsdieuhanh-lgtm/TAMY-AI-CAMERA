# TAMY AI CAMERA — Connector V0.2

Mục tiêu: kiểm tra khả năng kết nối PPCS trên camera V360 Pro FH8626V1 do người dùng sở hữu. Không sửa firmware, không quét Internet, không ghi thông tin camera lên GitHub.

Bản đầu là Android Bridge, chưa phải app giám sát AI độc lập. Mã tham chiếu: [GainSec/S.A.A.D.](https://github.com/GainSec/Super-Awesome-AI-Driver) (MIT) và [Sentinela AI](https://github.com/lnzindev/Minecraft-WebLab) (bridge thích nghi với V360 Pro). Phiên bản tham chiếu được cố định tại commit `58e10fc3cb033424f46dd9b57242e58b312252e0`.

## Kiểm tra trên Android
1. Tải APK debug từ Actions của repo này nếu build thành công.
2. Cài V0.2 và giữ nguyên V360 Pro chính thức đang cài. Mở TAMY CAMERA CONNECTOR, bấm TÌM THƯ VIỆN V360 PRO ĐÃ CÀI. App kiểm tra base APK, split APK theo ABI của tiến trình và thư mục native. Nhật ký hiển thị từng bước, kể cả lỗi JNI. Không cần trích APK thủ công. Nếu Android báo chữ ký khác, chỉ gỡ TAMY V0.1 (không gỡ V360 Pro) rồi cài V0.2.
3. Khi nhật ký báo SDK PPCS phản hồi và bridge lắng nghe, dùng dashboard tham chiếu Sentinela AI theo README của upstream (Termux hoặc PC qua adb). Nhập DID, mật khẩu camera và loại thiết bị của chính bạn. Loại 43 chỉ là tham chiếu, chưa xác nhận cho FH8626V1.
4. Kiểm tra lần lượt khởi tạo SDK, phiên PPCS, xác thực camera, video, âm thanh. Giữ camera kết nối Internet khi tạo phiên mới.

Bridge lắng nghe trên loopback 127.0.0.1:8766, không mở cổng router. Chỉ thử trên điện thoại tin cậy; các app khác trên cùng điện thoại có thể truy cập loopback. Đóng bridge khi không thử nghiệm. Không nhập mật khẩu hoặc UID vào GitHub. Không dùng bridge làm hệ thống giám sát 24/7.

Chưa xác nhận tương thích camera thực tế; chưa có chức năng AI. Không thay thế báo cháy hoặc thiết bị an toàn chuyên dụng.

Nếu lỗi, bấm SAO CHÉP NHẬT KÝ và gửi nội dung không chứa thông tin cá nhân. V0.2 chưa có giao diện xem camera độc lập; không khẳng định SDK tương thích trước khi kiểm thử trên máy thật.
