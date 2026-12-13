# TAMY AI CAMERA — Connector V0.3

Mục tiêu: kiểm tra truyền tải PPCS trên camera V360 Pro FH8626V1 do người dùng sở hữu. Không sửa firmware, không quét Internet, không ghi thông tin camera lên GitHub.

Mã tham chiếu: [GainSec/S.A.A.D.](https://github.com/GainSec/Super-Awesome-AI-Driver) (MIT) và [Sentinela AI](https://github.com/lnzindev/Minecraft-WebLab), commit `58e10fc3cb033424f46dd9b57242e58b312252e0`. V0.3 dùng cấu hình SDK tham chiếu trong lúc build; không đóng gói thư viện PPCS độc quyền.

## Kiểm tra V0.3
1. Tải APK debug từ Actions nếu build thành công. Giữ V360 Pro chính thức đã cài. Nếu Android báo khác chữ ký, chỉ gỡ TAMY V0.2.
2. Mở TAMY, bấm TÌM THƯ VIỆN V360 PRO ĐÃ CÀI. App kiểm tra base APK, split APK, ABI, thư mục native và SDK.
3. Nhập DID/ID đúng của camera thuộc quyền sở hữu của bạn (không phải IP, không nhập UID vào GitHub).
4. Giữ Internet cho camera và điện thoại. Chọn Mode 1 mặc định (tham chiếu upstream, chưa xác nhận cho FH8626V1), bấm KIỂM TRA KẾT NỐI PPCS. Nếu trả lỗi, có thể thử Mode 126 một lần.
5. Nhật ký hiển thị mã PPCS_Initialize, ConnectByServer nếu lỗi, PPCS_Check, mode trả về. Phiên thử đóng sau khi hoàn thành. Không ghi DID vào nhật ký kiểm tra kết nối. Nếu cần, sao chép log đã kiểm tra và che thông tin cá nhân.

V0.3 kiểm tra trực tiếp trong APK, tạm không mở socket bridge loopback (V0.2 có bridge cho Termux/PC). Chưa xác thực camera, chưa xem video/âm thanh, chưa có AI. Thành công ở tầng truyền tải không đồng nghĩa đăng nhập camera thành công.

Không thay thế thiết bị an toàn chuyên dụng.
