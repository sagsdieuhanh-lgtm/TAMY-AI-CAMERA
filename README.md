# TAMY AI CAMERA — Connector V0.5

Mục tiêu: kiểm tra truyền tải PPCS trên camera V360 Pro FH8626V1 do người dùng sở hữu. Không sửa firmware, không quét Internet, không ghi thông tin camera lên GitHub.

Mã tham chiếu: [GainSec/S.A.A.D.](https://github.com/GainSec/Super-Awesome-AI-Driver) (MIT) và [Sentinela AI](https://github.com/lnzindev/Minecraft-WebLab), commit `58e10fc3cb033424f46dd9b57242e58b312252e0`. V0.3 dùng cấu hình SDK tham chiếu trong lúc build; không đóng gói thư viện PPCS độc quyền.

## Kiểm tra V0.5
1. Tải APK debug từ Actions nếu build thành công. Giữ V360 Pro chính thức đã cài. Nếu Android báo khác chữ ký, chỉ gỡ TAMY V0.4.
2. Mở TAMY, bấm TÌM THƯ VIỆN V360 PRO ĐÃ CÀI. App kiểm tra base APK, split APK, ABI, thư mục native và SDK.
3. Nhập DID/ID đúng của camera thuộc quyền sở hữu của bạn (không phải IP, không nhập UID vào GitHub).
4. Nhập User ID hiển thị trong tài khoản V360 Pro hoặc User ID thiết bị nếu đã biết. Nếu chưa từng đặt mật khẩu thiết bị, có thể để trống trường mật khẩu để kiểm tra một lần. Không nhập mật khẩu tài khoản V360 Pro. User ID tài khoản có thể khác User ID mà PPCS yêu cầu; chưa xác nhận tương thích. Mode 1 đã kết nối tầng PPCS thành công trên thiết bị thử FH8626V1. Giữ Internet cho camera và điện thoại, bấm KIỂM TRA XÁC THỰC VÀ VIDEO. Chỉ dùng thông tin của camera mình sở hữu; không thử mật khẩu tự động.
5. Nhật ký hiển thị PPCS_Initialize, PPCS_Check, LOGIN ret, LIVE_START result, codec, kích thước và số gói video/audio nếu bật thử media. Dữ liệu mẫu không lưu hoặc phát; phiên thử đóng sau khi hoàn thành. Không ghi DID hoặc mật khẩu vào log. Nếu cần gửi log, kiểm tra và che thông tin cá nhân.

V0.5 kiểm tra trực tiếp trong APK, không mở socket bridge loopback. Xác thực và nhận media theo giao thức tham chiếu chưa được kiểm chứng trên camera thực tế. Chưa giải mã/phát video hoặc âm thanh, chưa có AI. Không thay đổi cấu hình thiết bị. Mật khẩu chỉ dùng cho phiên thử và không lưu lại. Chỉ gửi yêu cầu live sau khi camera trả mã xác thực 0; nếu bị từ chối, dừng phiên, không tự thử thông tin khác.

Không thay thế thiết bị an toàn chuyên dụng.
