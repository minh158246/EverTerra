# Hiện tượng tự nhiên của biển, sông và hồ

## Bản vào chơi

`build/playable/everterra-next-1.0.0-preview-01-currents.jar` là bản đã chạy trong Minecraft 26.3 trên Java 25. Bản này có dòng sông, thác, mạng hải lưu, bỏng và cóng trên hai dải hải lưu, cùng xoáy hội tụ. SHA-256 `F4C7E66806FE6B70BF73FA20E33058F21F3BA1BC745C18B51B2C6D30B1DF898B`.

`build/playable/everterra-next-1.0.0-preview-02-open-ocean.jar` đã qua Minecraft 26.3. Từ nơi lệnh tìm biome trả về `6063, 77, 2216`, lệnh mới `/everterra currents locate` xác minh biển tại `-81, 73, 1704`, có 7/9 cột nước sâu trong vùng kiểm tra và tốc độ hải lưu 0,119 block/tick.

`build/playable/everterra-next-1.0.0-preview-03-wind-waves.jar` chứa lệnh tìm biển đã sửa và sóng gió. Trên bản sao No Trees tại `X -81, Z 1704`, trường sóng tăng biên độ từ 0,014 lên 0,217 block khi chuyển từ trời quang sang dông, với quãng đón gió 96 block. Cả client lẫn server thực tế đều đạt kiểm tra. Xem `build/part36-wind-waves/live`. Lệnh `/everterra waves` xem hướng gió, quãng đón gió, biên độ và trạng thái sóng vỡ.

`build/playable/everterra-next-1.0.0-preview-04-storm-runoff.jar` thêm tăng lưu lượng và nước đục sau mưa. Trên cùng đoạn sông `(47, 72, -4067)`, đồ rơi đi 4,984 block lúc trời quang và 8,788 block trong dông. Độ đục mô hình đạt 0,587 khi trời mưa và lượng dòng chảy mặt giảm dần sau khi tạnh. Kiểm thử máy chủ Minecraft 26.3 tại `build/part35-storm-runoff/server`. Lệnh `/everterra runoff` xem trạng thái.

`build/playable/everterra-next-1.0.0-preview-05-lake-turnover.jar` thêm tầng nhiệt, oxy hòa tan và đảo trộn do gió. Trong bể hồ kiểm định sâu tám block dựng trên bản sao No Trees, mặt hồ 26,0 °C và đáy 7,2 °C khi trời quang. Khi dông, cột nước trộn thành khoảng 18,9 °C, oxy đáy tăng từ 2,5 lên 7,8 mg/L theo mô hình. `/everterra lake` trả đúng trạng thái trong Minecraft 26.3. Xem `build/part35-lake-turnover/server`.

`build/playable/everterra-next-1.0.0-preview-06-estuary-tides.jar` thêm dòng triều ở vùng nước thông với cửa sông. Trong kênh kiểm định trên bản sao No Trees, đồ thả trôi 4,29 block về phía sông khi triều lên, 5,14 block về phía biển khi triều xuống và đứng yên ở pha chùng. `/everterra coastal` báo mực triều và hướng dòng. Xem `build/part37-tidal-channel/server`. SHA-256 `21EFA0B94837F250464AB29CF7F3EA4E731D5F4D9CD740642D6E2F6E235F8D8B`.

`build/playable/everterra-next-1.0.0-preview-07-surf-currents.jar` thêm dòng dọc bờ và dòng chảy xa bờ ở khe bãi cát ngầm. Trong bãi kiểm định dưới cùng trận dông, đồ thả trôi ra biển 3,30 block trong 25 tick khi có khe và 2,42 block khi san bằng đáy. Dòng riêng qua khe đạt 0,047 block/tick. Xem `build/part37-surf-current/server/stdout-retry.txt`. JAR này cũng đã vào được bản sao thế giới trong client đồ họa Minecraft 26.3 và qua bài kiểm tra sóng biển tại `build/water-checkpoint-client`.

`build/playable/everterra-next-1.0.0-preview-08-whitewater.jar` thêm ghềnh nước trắng với bọt cuộn tại chỗ sau ngưỡng đáy nông. Cùng đoạn sông `(47, 72, -4067)`, cường độ ghềnh đạt 0,289 khi có ngưỡng và về 0 khi làm phẳng đáy. Minecraft 26.3 ghi 30 khung hình và xác nhận lớp bọt đổi họa tiết. Xem `build/part35-rapids-live` và dùng `/everterra rapids`.

`build/playable/everterra-next-1.0.0-preview-09-lake-seiche.jar` thêm mặt hồ dao động sau dông. Bể hồ kiểm định dài 53 block có hai bờ chênh khoảng 0,29 block lúc đầu; đồ thả ở giữa trôi 0,96 block theo một hướng rồi 0,69 block hướng ngược lại ở pha sau. Bể nhỏ tách rời đứng yên. Dùng `/everterra lake seiche`; xem `build/part35-lake-seiche/server/stdout.txt`.

`playable/everterra-next-1.0.0-preview-10-storm-surge.jar` thêm nước dâng do gió mạnh ở thềm biển nông. Bãi kiểm định cho kết quả 0,007 block khi trời quang, 0,460 khi dông, 0,363 khi bắt đầu rút; dòng đổi từ hướng vào bờ sang ra khơi. Minecraft đã vào bản đồ, vẽ 777 lượt sóng nâng và chụp được 14 khung hình. Bài ghi hình tự ngắt do số khung thấp hơn mục tiêu 20, còn bài mô phỏng chạy hết và đạt. `/everterra waves` báo nước dâng. Xem `build/part37-storm-surge/live`.

`playable/everterra-next-1.0.0-preview-11-estuary-plume.jar` thêm vệt phù sa ra biển. Trong cửa sông kiểm định sau dông, chỉ số đục tăng từ 0,406 lúc triều lên đến 0,523 lúc triều rút, giảm còn 0,206 ở xa hơn và về 0 khi chặn đường thông ra sông. Client Minecraft 26.3 chụp đủ 30 khung, xác nhận sóng đổi màu và thoát bài thử bình thường. Xem `build/part37-estuary-plume/live` hoặc dùng `/everterra coastal`.

`playable/everterra-next-1.0.0-preview-12-continuous-water.jar` gửi mẫu nước theo chunk Minecraft và vẽ dải mảnh theo hướng dòng, mép trong suốt. Trong client, 142 cột biển vẫn dùng đúng hiệu ứng cũ sau khi dời góc nhìn 31 block; nhìn được hiệu ứng ở mẫu xa 130 block. Ở sông, 375 cột giữ vị trí sau khi đổi góc nhìn và 24.702/25.074 lần đo chuyển động đi theo chiều dòng. Sóng gió thưa và tối bớt trong dông, đồng thời đổi hướng và ngắn lại khi vào vùng nông. Xem `build/continuous-water/validation-ocean` và `build/continuous-water/validation-river`. Đã mở đúng JAR này trong Singleplayer No Trees, quan sát 208 dải nước và thấy dải ở cách góc nhìn 142 block khi người chơi đứng yên. Xem `build/continuous-water/singleplayer/stdout-1.txt`. SHA-256 `06B5C836D61CC6601869791E1ACDC29E2AFE60E55405689904A0F534705F2FF2`.

`playable/everterra-next-1.0.0-preview-13-water-dynamics.jar` thêm thác và ghềnh nạp theo chunk, dòng sông vòng qua vật cản, gợn mưa trên mặt nước hở và vật nổi trôi theo sóng. Trong Minecraft 26.3, cùng các mặt thác tiếp tục chạy khi đổi góc nhìn. Một block đồ rơi lách qua đá và trôi gần 9 block về hạ lưu. Mưa tạo vòng nước trên sông và không tạo vòng dưới mái. Trong hồ kiểm định lúc dông, vật nổi trôi 0,915 block theo hướng sóng trong 130 tick. Lúc trời quang, vật đứng yên. Xem các báo cáo trong `build/continuous-water/validation-waterfall`, `build/river-obstacle`, `build/rain-ripples` và `build/wave-drift`. SHA-256 `751EBD693087DC4270A76448774A39E559D3F6F0155F23853469B21483105B0A`.

`playable/everterra-next-1.0.0-preview-14-seamless-waterfalls.jar` dùng cùng một họa tiết theo tọa độ thế giới cho các block liền kề của màn nước. Minecraft 26.3 xác nhận họa tiết tiếp tục cuộn xuống trên 20 mặt thác của bể thử khi đổi góc nhìn. Xem `build/continuous-water/validation-waterfall/client/sheets-stdout.txt`. SHA-256 `A91451D1DADB41E11449E248A756E31DF300F2E167F5F7BC1E242EDCD30173A7`.

`playable/everterra-next-1.0.0-preview-15-anchored-whirlpools.jar` nạp xoáy biển cùng chunk chứa tâm xoáy. Tại tâm tự sinh `(-23808, 62, 11750)`, hiệu ứng đã hiện khi người xem cách 76 block theo phương ngang và ở cao hơn mặt biển 44 block. Sau khi đổi góc nhìn, cùng một xoáy vẫn quay tại chỗ. Xem `build/part36-ocean-hazards/fitted-whirlpool/client/anchored-stdout.txt`. SHA-256 `3E2E8CF903C365D53206B9986BCFBBC0027EC1CBBF9C6ED0C180288420E0CC63`.

`playable/everterra-next-1.0.0-preview-16-flowing-whitewater.jar` đổi bọt ghềnh thành vệt hẹp có mép mờ. Vệt được cuốn về hạ lưu rồi tan ngay dưới ngưỡng đá. Bài thử Minecraft 26.3 ghi 30 khung, xác nhận 128 lần bọt dịch theo chiều dòng. Cường độ ghềnh là 0,289 khi có ngưỡng và về 0 khi san đáy. Xem `build/part35-rapids-live/client/feathered-stdout.txt` và `build/whitewater-check.txt`. SHA-256 `D42E14DDB72361C38B3188F8D23450E73C727802308898EBE4DA81112B79CF61`.

Cùng JAR đã qua kiểm tra vệt sau thuyền trên biển. Thuyền chèo 39,84 block, vệt tách đều về hai bên và tan hết sau khi dừng. Client ghi 30 khung hình và theo dõi 100 vệt riêng. Xem `build/boat-wake/live/client/final-stdout.txt`.

Đã mở đúng JAR này trong Singleplayer No Trees trên Java 25. Khi đứng yên, thấy 224 vệt nước, vệt xa nhất 142 block. Xem `build/continuous-water/singleplayer/preview16-stdout-1.txt`.

Thử nghiệm dùng bản sao `New World` của preset No Trees. Khi một nhóm thay đổi đã qua build và thử trong game, lưu một JAR có số preview mới trong `playable` để có thể tiếp tục từ bản đã kiểm chứng.

## Cách vào thử

- Biển khơi. Thế giới `EverTerra (Terrain Survey, No Trees)` với seed `-4999750378845221866`. Tọa độ đã kiểm tra là `/tp @s -81 73 1704`. Dùng `/everterra currents locate` với seed khác.
- Sông đã kiểm tra bằng một seed riêng `-3533921967243520660`. Đoạn thử nước chảy tự nhiên nằm tại `47, 72, -4067`.
- Nơi xem số liệu. `/everterra currents`, `/everterra waves`, `/everterra runoff`, `/everterra rapids`, `/everterra lake`, `/everterra lake seiche`, `/everterra coastal`.

## Tra cứu và phạm vi

- Biển và hồ lớn. Gió tạo sóng theo hướng thổi và quãng mặt nước đón gió. Sóng tiến vào vùng nông có thể dốc lên và vỡ gần bờ. [NOAA về sóng](https://oceanservice.noaa.gov/education/tutorial_currents/03coastal1.html)
- Ven biển và cửa sông. Triều tạo dòng vào ra ở vùng bờ và cửa sông. Điều kiện sóng ven bờ có thể hình thành luồng chảy ra khơi. [NOAA về triều và dòng chảy](https://oceanservice.noaa.gov/facts/tidescurrents.html), [NOAA về dòng chảy xa bờ](https://oceanservice.noaa.gov/education/tutorial_currents/03coastal3.html)
- Sông. Mưa làm tăng dòng chảy mặt và có thể đưa thêm bùn cát vào kênh, làm nước đục. [USGS về dòng chảy mặt](https://www.usgs.gov/water-science-school/science/surface-runoff-and-water-cycle)
- Sông. Đoạn ghềnh nơi dòng nhanh gặp đáy nông và vũng sâu tạo sóng đứng và bọt. [NPS về ghềnh nước trắng](https://www.nps.gov/articles/river-and-stream-safety.htm)
- Hồ sau dông. Gió mạnh dồn nước về một đầu hồ và khi gió giảm, nước dội qua lại giữa hai bờ. [NOAA về seiche](https://oceanservice.noaa.gov/facts/seiche.html)
- Hồ. Chênh lệch nhiệt độ theo độ sâu có thể tạo các tầng nước. Khi chênh lệch giảm, gió có thể trộn cột nước. Oxy hòa tan trong các tầng có thể khác nhau. [EPA về hồ và đảo trộn](https://cfpub.epa.gov/watertrain/pdf/limnology.pdf)

- Ven biển. Gió bão dồn nước về bờ, đặc biệt trên thềm nông. [NOAA về nước dâng do bão](https://vlab.noaa.gov/web/mdl/about-storm-surge)

- Cửa sông. Nước sông đục hòa vào biển và loãng dần khi đi xa cửa sông. [NASA về vệt phù sa sau mưa](https://science.nasa.gov/earth/earth-observatory/mississippi-river-sediment-plume-1257/)

- Vùng nước nông. Trên thềm cát trong bài thử Minecraft 26.3, góc sóng giảm từ 36,9° còn 19,2° so với hướng vào bờ và bước sóng giảm từ 7,57 còn 4,15 block. Xem `build/wave-refraction/server/verified-stdout.txt`. [USGS về khúc xạ sóng](https://pubs.usgs.gov/circ/1417/circ1417.pdf#page=74)

## Preview 20 · Xoáy nước ba chiều

Đã thử đúng JAR `playable/everterra-next-1.0.0-preview-20-3d-whirlpools.jar` trên Minecraft 26.3, JDK 25, Fabric, Vulkan. Mặt nước lõm theo xoáy, hướng nước thay đổi từng ô và có dòng hút xuống tác động đến thuyền, vật rơi và người bơi. Mô hình giữ vị trí theo seed. Đã sửa đà rơi khi vào nước, bọt trong suốt và cập nhật lại bề mặt sau khi chuyển chunk. Không ghi đè block nước. Build và 17 kiểm định đạt, singleplayer ghi ALPHA PASS. Xem [hướng dẫn, giới hạn, lệnh chạy lại và kết quả](Output/alpha/Preview20/README.md), [video thuyền bị cuốn](Output/alpha/Preview20/vortex.mp4). Cần đo riêng hiệu năng khi không quay và thử thuyền có người lái, máy chủ nhiều người cùng trình dựng hình khác.

## Preview 21.1 · Xoáy theo thời tiết

Đã kiểm tra JAR `playable/everterra-next-1.0.0-preview-21.1-storm-whirlpools.jar` trong Minecraft 26.3, JDK 25. Xoáy quay nhanh hơn, tăng lực dần khi mưa và dông, giữ tiến trình khi đi xa và mở lại save. Đã chỉnh thuyền chìm sớm ở 21. Qua build, 18 kiểm định và ALPHA PASS ở lượt weather2. [Hướng dẫn và kết quả](Output/alpha/Preview21/README.md) · [Video](Output/alpha/Preview21/comparison.mp4). Tạm dừng trước phần sóng nhấp nhô đánh bờ và cập nhật từ xa cho các hệ khác.


## Preview 22.1 — Deep whirlpool, double force, individual power (verified)

Preview 22 and 22.1 are separate builds based on 21.1, preserving the tested old terrain while new seabed/biome research remains separate. 22.1 passes the full Sodium client alpha test (including set/reset at 95%, saving/reopening world, item/boat/swimmer, weather) and 19 Gradle checks. JAR: playable/everterra-next-1.0.0-preview-22.1-double-force-power.jar. SHA256: 78FE0A0DEB67C020459728820EC45D8D9F54F0247BAE0C4E5E0FBDA7F8CEB4B6. Source reuse: Output/reuse/EverTerra-Whirlpool-Preview22.1.zip. Test proof: Output/alpha/Preview22.1/README.md. Commands: /everterra currents whirlpool power [21..100|reset] and /everterra currents locate whirlpool. No live Prism save or mods changed. Wider outer influence remains a separately proposed improvement.


## Preview 23 — Ocean bathymetry and validated locate (Part 35 continuation)

Build + five diagnostics completed, both Minecraft 26.3 Sodium client world profiles ALPHA PASS. Terrain Survey ocean 26/deep 52 blocks; normal EverTerra user seed 6272189672672134351 ocean 49/deep 81 blocks. All six returned biome coordinates verified at their actual Y with safe headroom. New world presets only; old noise settings unchanged. Includes already tested Preview22.1 vortex features. JAR playable/everterra-next-1.0.0-preview-23-ocean-bathymetry.jar SHA256 C5280B8D11BFEFE2B88BA9EB3AB7F9C0238A6CB4A31668BD9E9B472B0E20929A. See Output/alpha/Preview23/README.md.
