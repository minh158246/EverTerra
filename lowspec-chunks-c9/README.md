# LowSpec Chunks C9 — Alpha 2 (Minecraft 26.3)

Bản thử mod tối ưu chunk độc lập, kế thừa heightmap và hàng đợi chuẩn bị chunk của alpha.1, thêm chuẩn bị trước địa hình Frontier theo đúng tầng C9. Không thay đổi thuật toán worldgen, seed, chiều cao, texture, model hoặc cơ chế boss.

**Cần phân biệt:** heightmap là phần tự tối ưu khi tạo chunk; chuẩn bị chunk/lớp địa hình chạy khi người dùng gọi lệnh, chuyển chi phí sinh địa hình sang trước lúc khám phá. Chưa chứng minh nhanh hơn toàn bộ quá trình tải chunk lạnh và không cam kết FPS.

## Cài đặt

- Minecraft Java 26.3, Fabric Loader 0.20.1+, Java 25, Fabric API tương thích 26.3. Có thể chạy riêng không có EverTerra.
- Với C9, dùng bộ 6 JAR [P144.25 Living Streets](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-c9-preview.144.25), gồm Height Engine `storagefix.2`. Giữ nguyên các mod EverTerra; chỉ thêm LowSpec Chunks alpha.2 vào `mods`.
- Nếu từng dùng LowSpec Chunks alpha.1, bỏ JAR đó trước. Không cài cùng lúc hai JAR có ID `lowspec_chunks`. Không cần resource pack.
- Sao lưu save hoặc thử world mới. Chưa kiểm chứng chạy chung mọi bản Sodium/C2ME/Fast Noise/Chunky, LowSpec RC4 hay bộ shader. Khi C2ME/Fast Noise đã được phát hiện, phần sparse heightmap tự tắt để tránh đè phương thức của nhau.

## Lệnh (cần quyền quản trị/cheat)

| Lệnh | Tác dụng |
|---|---|
| `/lschunks status` | Tình trạng công việc, số chunk, lỗi, giới hạn, thống kê heightmap. |
| `/lschunks start 1` | Chuẩn bị trước vùng 3×3 chunk quanh vị trí hiện tại. |
| `/lschunks at <x> <z> <r>` | Chọn tâm X/Z theo block, bán kính 0–16 chunk; tổng (2r+1)². |
| `/lschunks realm <id> <x> <z> <r>` | Riêng C9 P144.25: chuẩn bị cả Frontier của tầng 1–9, r=0–4. |
| `/lschunks pause`, `/lschunks resume` | Dừng cấp việc mới / tiếp tục. Realm đang chờ được nhả ticket rồi đưa lại đầu hàng đợi. |
| `/lschunks cancel` | Hủy hàng đợi hiện tại, nhả ticket riêng của mod; không xóa chunk đã sinh. |

Không tự sinh trước vùng xung quanh nếu chưa gọi lệnh. C9 cao dùng tối đa một chunk đang chờ, một lần tạo Frontier mỗi tick; kiểm soát thời gian tick và bộ nhớ; chỉ nên thử bán kính 1–2 trước. Không tự dịch chuyển hoặc mở khóa tầng.

**Ví dụ:** trên đúng world Nine Heavens seed 42, `/lschunks realm 5 -16408 9608 0` chuẩn bị 1 chunk Penglai ở khu vực ngoài bán kính trung tâm. Đợi `complete 1/1, failed=0`. Giá trị `frontierGenerated=1` nghĩa là tạo mới; bằng 0 nếu đã có hoặc thuộc vùng trung tâm. Tọa độ khác với seed khác. Dùng bán kính 1 nếu muốn 9 chunk (tốn thêm thời gian/dung lượng); kiểm tra bằng `/lschunks status`. Lệnh không hoạt động trên bản C9 khác hoặc world không bật Frontier; các lệnh X/Z thông thường vẫn dùng được.

Phần tự tối ưu heightmap có thể tắt khi so đối chứng với JVM argument `-Dlowspecchunks.vanillaHeights=true`. Không dùng cách này để bật cưỡng bức trên mod không tương thích.

## Build từ source

`python build.py` sử dụng Java 25 và classpath dev của Minecraft 26.3 từ EverTerra. Có thể cung cấp `MC26_CLASSPATH` và `C9_COMPILE_CLASSPATH` (classpath với 6 JAR P144.25 đã kiểm chứng; C9 chỉ là compile-only, không bắt buộc lúc chạy).

Tham khảo kiến trúc [C2ME](https://github.com/RelativityMC/C2ME-fabric), [Fast Noise](https://modrinth.com/mod/zfastnoise) và [Chunky](https://github.com/pop4959/Chunky). Triển khai LowSpec riêng, không chép thư viện hoặc ghi đè toàn bộ hệ thống chunk của họ.
