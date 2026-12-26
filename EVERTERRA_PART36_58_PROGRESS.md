# Tiến độ EverTerra Next, Part 36–58

## Part 36 — Marine Ecology & Ocean Food Webs

**Trạng thái:** Mô hình và tích hợp đã qua kiểm định Gradle và Minecraft 26.3.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Ánh sáng giảm theo cao độ dưới mặt biển. Sản xuất sơ cấp dừng dưới tầng sáng 200 m. Mùn bã từ tầng trên hỗ trợ sinh cảnh sâu. [NOAA về ánh sáng](https://oceanservice.noaa.gov/facts/light_travel.html), [NOAA về nguồn thức ăn ở tầng sâu](https://oceanexplorer.noaa.gov/wp-content/uploads/2012/09/section5.pdf#page=4) |
| System Design | Marine Ecology thuộc Ecosystem. Geography và Terrain cung cấp độ sâu. Minecraft lấy dữ liệu từ các cột nước biển đã tải. |
| Data Architecture | Đầu vào môi trường và kết quả mô hình là các giá trị bất biến. Thực thể sống là trạng thái Minecraft và được lưu theo cơ chế của game. |
| System Interactions | Mô hình đọc độ sâu, độ ấm và nguồn dinh dưỡng. Quy tắc tuyển bổ sung đọc mật độ sinh vật sống và điều kiện nước tại điểm sinh. |
| Simulation Model | Tách thềm, biển khơi, tầng nước sâu, đáy sâu. Điểm mùn bã, nhóm tiêu thụ và cá mồi dùng cho điều kiện sinh vật. Các hệ số hiện phục vụ gameplay. |
| Minecraft Implementation | `/everterra marine` khảo sát cột biển. Data pack tùy chọn `everterra_next:marine` bật cơ chế sinh bổ sung quanh người chơi, tuân theo `minecraft:spawn_mobs`. |
| Performance | Tối đa tám điểm thử mỗi 200 tick ở Overworld, một lượt sinh thành công tối đa. Chỉ đọc chunk đã tải. Phép đo cục bộ 200.000 mẫu mô hình mất khoảng 51 ms. |
| Validation | JDK 25.0.5. `build test runMarineEcologyDiagnostics runHydrologyDiagnostics runFreshwaterEcologyDiagnostics` đạt. Kiểm tra các seed 42, 12345, 987654321, chuyển tiếp năng lượng trong mô hình và tính lặp lại mẫu. |

Máy chủ thử nghiệm seed 42 và 12345 xác nhận cá tuyết, mực và cá heo qua bộ gọi kiểm định của quy tắc tuyển bổ sung. Hai cột liền kề ở phía đối diện ranh giới chunk có cùng độ sâu và cùng điểm lưới thức ăn. Tắt `spawn_mobs` chặn lần tuyển bổ sung tiếp theo. Các lần thử lưu game thành công. Nhật ký nằm trong `build/freshwater-world-42-marine-c/logs/latest.log` và `build/freshwater-world-12345-marine-d/logs/latest.log`. Gói có thẻ biome để được Fabric nhận diện và để các pack khác có điểm tương thích.

**Nguồn dự án:** `OceanBathymetryDiagnostics.java` xác định cách lấy độ sâu từ cao độ âm. `OceanTerrainIntegrationDiagnostics.java` cho thấy cách phân tích vùng biển theo seed và giữ mô hình địa hình làm nguồn dữ liệu. `GeographyEngine.sampleTerrain` được tái sử dụng qua API hiện hữu. Mô hình lưới thức ăn và bộ tích hợp Minecraft được viết cho EverTerra, dựa trên diễn giải nguyên lý từ NOAA. Lượt rà project và thư mục nguồn đã tham chiếu chưa tìm thấy tài liệu có tiêu đề **EVERTERRA SERIES MASTER PROJECT ARCHITECTURE**, nguồn riêng cho Part 36 hay repo GitHub tham chiếu. Workspace hiện thiếu metadata Git, nên không thể đối chiếu lịch sử thay đổi hoặc remote từ thư mục này.

**Kích hoạt máy chủ thử:** Đặt `initial-enabled-packs=vanilla,everterra_next:marine` trước khi tạo thế giới. Có thể bật kèm `everterra_next:freshwater`.

**Giới hạn:** Hệ số 6 m quy chiếu mỗi block là quy đổi gameplay cho chiều sâu Minecraft. Các mức hỗ trợ mang tính tương đối, chưa hiệu chuẩn theo sinh khối thực đo. Sinh vật vanilla giữ AI gốc. Mô hình lưới thức ăn của phần này chưa mô phỏng xuất cư hay quan hệ săn mồi theo cặp loài.

### Hải lưu mặt biển

EverTerra tạo các vòng hoàn lưu theo seed. Trường hướng và tốc độ lấy từ các dải dòng ngoài khơi và địa hình đáy biển. Ở mép lục địa, phép tính hướng dòng chạy dọc theo độ sâu thay đổi. Chỉ số ấm hoặc lạnh diễn tả chênh lệch nhiệt độ tương đối của dòng đi vào vùng nước, với vận tốc quy đổi cho gameplay. Cơ sở cho cấu trúc vòng hoàn lưu mặt biển lấy từ [NOAA Boundary Currents](https://oceanservice.noaa.gov/education/tutorial_currents/04currents3.html).

Bản đồ, họa tiết chuyển động và lực trôi dùng cùng trường vận tốc. Minecraft áp dụng lực cho đồ rơi, thuyền và người bơi ở nước biển đã tải, giảm dần theo độ sâu. Khi cả dòng sông lẫn dòng biển hiện diện, hợp vận tốc giữ phần lớn động lượng sông ở mép cửa sông. Tính địa hình chạy ở luồng nền và việc vẽ mặt nước có ngân sách theo lượt.

Lệnh `/everterra currents` xem hướng và tốc độ tại tọa độ hiện tại. `/everterra currents map` xuất ảnh quy mô đại dương vào `everterra-surveys` trong thư mục chạy game hoặc máy chủ. `/everterra currents map regional` xuất ảnh phóng gần hơn.

`runOceanCurrentDiagnostics` kiểm tra tính lặp theo seed, độ liên tục trên ranh giới chunk, hướng chạy dọc bờ, một tuyến xuyên eo biển và một vòng hoàn lưu kín. Lượt kiểm định Java 25 xuất bản đồ theo seed `New World` tại `build/part36-ocean-currents/ocean-current-map.png`.

Minecraft 26.3 chạy JAR cuối trên bản sao New World tại (-24000, 62, 12000). Dòng hướng bắc với vận tốc trường 2,50 block/giây. Sau khi bật mô phỏng, đồ rơi trôi 23,19 block và vượt ranh giới chunk, thuyền không người trôi 13,85 block, người bơi không nhập phím trôi 6,95 block. Lệnh khảo sát trả cùng hướng dòng. Client dựng 30 khung hình với họa tiết mặt biển chuyển động về bắc. Clip và nhật ký nằm trong build/part36-ocean-currents/surface-final.

### Dòng nóng, dòng lạnh và xoáy hội tụ

Dòng nóng gây sát thương lửa sau ba giây ngâm liên tục. Hiệu ứng Kháng lửa chặn sát thương này. Dòng lạnh tích cóng theo cơ chế đóng băng Minecraft và gây sát thương khi mức cóng đầy. Hai hiệu ứng chỉ áp dụng khi nhân vật ở trong nước dòng biển. Khi rời dòng, thời gian tiếp xúc được tính lại.

Xoáy chỉ sinh ở vùng có luồng nóng và luồng lạnh cùng hướng vào điểm gặp. Lực xoay kéo vật trôi vào gần tâm, giảm về không ở mắt xoáy và hòa vào luồng ngoài biên. Máy chủ thu bán kính theo mặt biển thực tế quanh bờ, băng hoặc công trình. Cùng hướng xoay đó điều khiển bọt trên mặt nước. Lệnh `/everterra currents` ghi dải nhiệt và tọa độ điểm hội tụ của ô đang khảo sát.

`runOceanCurrentDiagnostics` kiểm tra phân loại nóng lạnh, điều kiện hội tụ, chiều xoay, lực kéo vào tâm và giới hạn vận tốc. `build validateWorldSimulation` đạt trên Java 25.

Minecraft 26.3 trên bản sao New World xác nhận dòng nóng gây sát thương lửa và Kháng lửa chặn các lượt sát thương tiếp theo. Dòng lạnh đạt 124/140 tick cóng ở mẫu cuối và đã gây sát thương đóng băng. Xoáy tự nhiên tại (-23808, 62, 11750) thu bán kính từ 17 xuống 11 block để vừa vùng nước giữa các tảng băng. Đồ rơi quay 6,20 rad và tiến từ 4,62 đến 1,77 block cách tâm. Client dựng đủ 30 khung hình và xác nhận xoay cùng chiều. Clip và nhật ký nằm trong build/part36-ocean-hazards/fitted-whirlpool.

## Part 37 — Coastal, Estuarine & Transitional Ecosystems

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Nước biển lấy mốc 35 ppt. Khoảng cách theo đường nước và pha triều làm thay đổi mức pha trộn. [NOAA về nước lợ](https://oceanservice.noaa.gov/education/tutorial_estuaries/est01_whatis.html), [NOAA về lưu thông cửa sông](https://oceanservice.noaa.gov/education/tutorial_estuaries/est05_circulation.html) |
| System Design | Ecosystem phân loại từ nước thực tế và biome của ô nguồn, trên mặt cắt ngang mực biển Minecraft. |
| Data Architecture | Kết quả bất biến, gồm độ mặn và khoảng cách theo đường nước tới sông và biển. Chưa có trường độ mặn phải lưu riêng trong save. |
| System Interactions | Lấy nguồn nước ngọt từ biome sông và nguồn mặn từ biome biển. Quy tắc biển gọi phân loại để tuyển bổ sung cá hồi ở vùng cửa sông phù hợp. |
| Simulation Model | Duyệt đường nước bốn hướng với bán kính 20 block, vật cản cắt đường truyền. Phân biệt vùng chưa thể kết luận khi chunk chưa tải. |
| Minecraft Implementation | `/everterra coastal` báo sinh cảnh, độ mặn và khoảng cách tới nguồn nước. Data pack biển cũng bật quy tắc cá hồi ở vùng cửa sông. |
| Performance | Tối đa một phép duyệt cửa sông mỗi 200 tick cho tuyển bổ sung. Chỉ đọc chunk đã tải, với tối đa 841 vị trí trong miền tìm kiếm. |
| Validation | `runCoastalEcologyDiagnostics` kiểm tra dải mặn, thủy triều, vật cản, nước nội địa và ranh giới chunk âm/dương. Bài thử Minecraft dùng kênh sông–biển dựng trong save riêng. |

**Nguồn dự án:** `ContinentalMargin_Audit.txt` và `ContinentalCoastDistanceDiagnostics.java` cho bối cảnh khoảng cách ven biển quy mô địa lý. Mô hình Minecraft mới đo đường nước liền kề để xét vật cản ở quy mô chunk. Không tìm thấy tài liệu nghiên cứu riêng hay repo tham chiếu Part 37 trong các nguồn đã cung cấp và rà soát. Không sao chép mã hoặc tài nguyên bên ngoài.

**Trạng thái:** Gradle và diagnostic đã đạt. Máy chủ Minecraft xác nhận nước lợ ở hai phía ranh giới chunk, cá hồi xuất hiện và độ mặn trở về 0 ppt khi chặn đường nước. Lượt đầu trên seed 12345 phát hiện nội suy biome hiển thị làm lệch nguồn nước tại vật cản. Sau khi đọc ô biome lưu trong chunk, cả seed 12345 và 42 vượt qua kiểm tra. Nhật ký nằm trong `build/freshwater-world-12345-coastal-c/logs/latest.log` và `build/freshwater-world-42-coastal-d/logs/latest.log`.

**Giới hạn:** Mô hình triều chỉ thay đổi điểm pha trộn. Mặt cắt không mô phỏng thay đổi mực nước, phân tầng theo chiều sâu hay lưu lượng mạng sông Minecraft. Kết quả phân loại chỉ áp dụng trong phạm vi quan sát.

## Part 38 — Species Interactions & Ecological Relationships

**Trạng thái:** Gradle, diagnostic và bài thử hành vi trong Minecraft đã đạt. Với hai con mồi, cá heo nghỉ. Với ba con mồi, cá heo tấn công một cá tuyết và lần chạy ngay sau đó trở về trạng thái nghỉ. Sau khi dừng và mở lại save, cá heo vẫn có dấu tick ăn gần nhất `101` và nghỉ đúng hồi chiêu. Nhật ký tải lại nằm trong `build/freshwater-world-12345-feeding-a/logs/latest.log`.

**Nguồn:** Dùng lớp tích hợp cá heo và nhóm cá mồi của Part 36. Không tìm thấy nguồn hoặc repo riêng cho Part 38 trong workspace. Quan hệ cá heo với cá và mực lấy cơ sở từ [NOAA Fisheries](https://www.fisheries.noaa.gov/species/common-bottlenose-dolphin/science?page=1). Quy tắc thời gian nghỉ, nơi trú và số con mồi tối thiểu là thiết kế gameplay mới.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Cá heo săn cá và mực, áp lực săn giảm ở nơi có thực vật làm chỗ trú. |
| System Design | Mô hình quyết định tách khỏi điều hướng và cơ chế sát thương Minecraft. |
| Data Architecture | Đóng dấu tick ăn gần nhất trên từng cá heo bằng dữ liệu thực thể Fabric có lưu. |
| System Interactions | Chỉ nhắm sinh vật biển do mod quản lý, tránh cá từ xô, sinh vật đặt tên và mục tiêu bị che khuất. |
| Simulation Model | Cá heo nghỉ, đuổi hoặc tấn công theo khoảng cách, số con mồi và thời gian nghỉ. |
| Minecraft Implementation | Tích hợp định kỳ vào pack biển. Dùng điều hướng và sát thương gốc, vùng trú đối chiếu với rong/cỏ biển thật. |
| Performance | Tối đa một cá heo được lấy mẫu mỗi 40 tick, với tìm kiếm con mồi trong 8 block. |
| Validation | `runMarineFeedingDiagnostics` xét khoảng cách, che khuất, nơi trú, hồi chiêu và số con mồi tối thiểu. Bài thử máy chủ kiểm tra sức khỏe con mồi và tải lại dấu thời gian từ save. |

## Part 39 — Population Dynamics & Migration

**Trạng thái:** Đã tích hợp tuyến di cư và mật độ vùng ươm theo độ mặn. Gradle đã chạy thành công `build test runSalmonMigrationDiagnostics runCoastalEcologyDiagnostics runMarineFeedingDiagnostics runMarineEcologyDiagnostics runHydrologyDiagnostics runFreshwaterEcologyDiagnostics`. Trong Minecraft, cá bơi tới ô biển x=20, qua ranh giới chunk x=16. Sau khi lưu và tải lại, tick rời nơi cư trú vẫn là `6245`. Bộ thử cho kết thúc thời gian cư trú và cá bơi về ô sông x=11. Xem `build/freshwater-world-12345-migration-b/logs/outbound.log` và `latest.log` cùng thư mục.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Cá hồi di chuyển qua sông, cửa sông và biển trong vòng đời. [NOAA Fisheries](https://www.fisheries.noaa.gov/west-coast/sustainable-fisheries/salmon-life-cycle-and-seasonal-fishery-planning) |
| System Design | Coastal Ecology sở hữu đường nước. Ecology Marine sở hữu quy tắc quần thể, hướng và thời gian cư trú. Minecraft điều hướng thực thể. |
| Data Architecture | Hướng tới biển hoặc sông và tick sớm nhất được rời nơi cư trú lưu trên từng cá hồi bằng Fabric attachment. |
| System Interactions | Độ mặn cửa sông điều chỉnh sức chứa vùng ươm. Vật cản và chunk chưa tải giới hạn đường di cư. |
| Simulation Model | Tăng sức chứa cục bộ tại vùng nước lợ trung gian. Khi đến một đầu tuyến, cá tạm cư trú rồi đổi hướng. |
| Minecraft Implementation | Cá hồi thuộc pack biển bơi tới các điểm trung gian bằng điều hướng gốc. Cá từ xô và cá được đặt tên được giữ ngoài quy tắc. |
| Performance | Tối đa một cá hồi được lấy mẫu mỗi 40 tick. Đường nước dùng miền tìm kiếm 20 block và các điểm trung gian cách tối đa bốn bước. Phép đo cục bộ 10.000 lượt duyệt toàn miền mất trung bình 19,4 µs/lượt với đầu vào tổng hợp trong bộ nhớ. |
| Validation | `runSalmonMigrationDiagnostics` kiểm tra sức chứa, chuyển pha và mã hóa trạng thái. `runCoastalEcologyDiagnostics` kiểm tra bước định tuyến qua ranh giới chunk và vật cản. |

**Nguồn dự án:** `FreshwaterPopulation.java` cung cấp mẫu giới hạn mật độ cục bộ. `CoastalEcology.java` cung cấp đường nước có xét vật cản. Không tìm thấy nghiên cứu hoặc repo riêng của Part 39 trong nguồn đã rà. Thời gian cư trú và sức chứa là thông số gameplay mới viết cho EverTerra.

**Giới hạn:** Định tuyến hiện thuộc quy mô vùng đã tải gần người chơi. Vòng đời mô hình hóa bằng hai hướng và thời gian cư trú, với sức chứa tại cửa sông. Các giai đoạn tuổi và mô phỏng quần thể xa vẫn còn thiếu.

## Part 40 — Ecosystem Succession & Evolution

**Trạng thái:** Gradle và `runMarineSuccessionDiagnostics` đạt. Bài thử Minecraft seed 12345 xác nhận cỏ lan vào ô (24, 59, 3), cá hồi sinh bổ sung nhận đặc tính `11`, và `mob_griefing=false` chặn lần lan tiếp theo. Đọc lại NBT từ save cho thấy ô cỏ và đặc tính cá còn được lưu. Lượt thử đầu dùng nền cát thiếu giá đỡ, nên đổi dữ liệu thử sang đất sét. Xem `build/freshwater-world-12345-succession-b/logs/latest.log`.

**Nguồn:** Đọc lại quy tắc tìm sinh cảnh biển và mật độ vùng ươm của Part 36–39. Không tìm thấy nghiên cứu hoặc repo riêng Part 40 trong workspace. Tham chiếu [NOAA về tái định cư cỏ biển](https://www.fisheries.noaa.gov/s3/dam-migration/2017-dwarf-seahorse-status-review-final-508-1-.pdf#page=4) và [OpenStax về biến thiên di truyền và chọn lọc](https://openstax.org/books/biology/pages/19-2-population-genetics). Mã và quy đổi gameplay mới viết cho EverTerra.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Cỏ biển tái chiếm nền phù hợp khi còn nguồn thực vật và đủ ánh sáng. Cá hồi mang đặc tính ưa độ mặn có thể kế thừa và biến thiên. |
| System Design | Điều kiện tiến triển tách khỏi việc đặt block, sinh thực thể và lịch chạy. |
| Data Architecture | Block cỏ biển là trạng thái Minecraft. Đặc tính ưa độ mặn lưu trong attachment số nguyên từ 5 đến 25 trên cá hồi. |
| System Interactions | Đọc ánh sáng, đáy biển, cỏ lân cận, độ mặn và đặc tính cá trưởng thành trong vùng ươm. Cỏ mới tạo nơi trú theo quy tắc Part 38. |
| Simulation Model | Cỏ lan cục bộ. Khi có cá bố mẹ phù hợp, độ mặn ưu tiên đặc tính gần điều kiện hiện tại và đôi lúc tạo sai khác một đơn vị. |
| Minecraft Implementation | Cỏ mọc trong pack biển khi `mob_griefing` bật. Quy tắc kế thừa chạy cùng lần bổ sung cá hồi cửa sông. |
| Performance | Tối đa một mẫu phục hồi mỗi 600 tick. Chỉ xét bốn ô kề đã tải và cá trong vùng giới hạn. |
| Validation | `runMarineSuccessionDiagnostics` kiểm tra nguồn cỏ, ánh sáng, lựa chọn đặc tính và giới hạn biến thiên. |

**Giới hạn:** Đặc tính là biến mô phỏng gameplay. Chưa có mô hình gene, phát sinh loài, tuổi cây hay cư trú xa.

## Part 41 — Integrated Ecosystem Simulation

**Trạng thái:** Gradle và diagnostics đạt. Trong save seed 12345 bật hai pack, `/everterra ecosystem` báo 16,55 ppt và chặn tuyển bổ sung nước ngọt. Cá hồi cửa sông xuất hiện qua đường tuyển bổ sung Part 37. Sau khi chặn đường ra biển, độ mặn về 0 ppt và cổng nước ngọt mở lại. Với pack biển tắt, bài thử hồi quy Part 35 vẫn phục hồi cá hồi, nòng nọc và axolotl. Xem `build/freshwater-world-12345-integrated-a/logs/latest.log` và `build/freshwater-world-12345-integrated-freshwater/logs/latest.log`.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Dùng độ mặn từ mô hình cửa sông để phân biệt khả năng tuyển bổ sung của quần thể nước ngọt. [NOAA về mô hình hệ sinh thái](https://www.fisheries.noaa.gov/national/ecosystems/ecosystem-modeling) |
| System Design | Bộ điều phối chọn cùng một người chơi và cùng mốc tick. Từng hệ giữ quy tắc riêng. |
| Data Architecture | Tiếp tục dùng địa hình, biome, thực thể và attachment hiện có. Bộ điều phối chỉ chia sẻ tọa độ và tick. |
| System Interactions | Khi pack biển bật, Part 35 dùng độ mặn Part 37 cho cột nước gần mực biển. Vùng từ 5 ppt chặn tuyển bổ sung nước ngọt. |
| Simulation Model | Các chu kỳ hiện có giữ nhịp riêng. Cỏ biển, săn mồi, di cư, sinh vật cửa sông và tuyển bổ sung nước ngọt chạy qua cùng điểm điều phối. |
| Minecraft Implementation | `/everterra ecosystem` hiển thị trạng thái hai pack, độ mặn và điều kiện tuyển bổ sung tại vùng chuyển tiếp. |
| Performance | Chọn người chơi tối đa mỗi 20 tick. Mỗi hệ tiếp tục dùng giới hạn riêng và chỉ xét cột nước đã tải. |
| Validation | Chẩn đoán điều kiện mặn, nước ngọt, trạng thái chưa rõ và pack tắt. Chạy thử kênh sông–biển cùng hai pack và kiểm tra hồi quy axolotl khi pack biển tắt. |

**Nguồn dự án:** Dùng các API từ `FreshwaterPopulation`, `CoastalWorld`, `MarineWorld` và staging của các Part trước. Không tìm thấy repo riêng hay báo cáo Part 41 được cung cấp. Bộ điều phối và điều kiện chia sẻ độ mặn mới viết cho EverTerra.

## Part 42 — Human Survival & Physiology

**Trạng thái:** Gradle, diagnostics và Minecraft 26.3 đã đạt. Bài thử dùng người chơi mô phỏng trên máy chủ và gọi đường tiêu thụ vật phẩm gốc. Trạng thái căng thẳng áp dụng chậm. Thuốc nền giữ chỉ số nước `0,099`, còn chai nước nâng lên `0,499`. Ghi rồi đọc lại NBT trên một thực thể người chơi khác cho kết quả trùng khớp. Xem `build/freshwater-world-12345-physiology-b/logs/latest.log`.

**Nguồn:** Không tìm thấy file nghiên cứu hay repo riêng Part 42 trong workspace. Tham chiếu [OpenStax về cân bằng nước và điều hòa nhiệt](https://openstax.org/books/concepts-biology/pages/16-1-homeostasis-and-osmoregulation). Thang đo, tốc độ mất nước và hiệu ứng trên người chơi là quy tắc gameplay.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Hoạt động và nhiệt làm tăng nhu cầu nước. Ngâm nước và nghỉ làm thay đổi tải nhiệt và mệt mỏi. |
| System Design | Mô hình thuần nhận chỉ số môi trường và trạng thái hoạt động. Server Minecraft sở hữu hiệu ứng và đường uống nước. |
| Data Architecture | Gắn ba chỉ số chuẩn hóa lên người chơi qua attachment lưu bằng codec. |
| System Interactions | Đọc nhiệt biome, nước, chạy nước rút và ngủ. Trạng thái căng thẳng có thể làm chậm và tăng hao đói vanilla. |
| Simulation Model | Cập nhật một lần mỗi giây chơi hoạt động. Uống chai nước bổ sung 40 điểm phần trăm, tối đa 100%. |
| Minecraft Implementation | Bật `everterra_next:survival` để áp dụng cho người chơi sinh tồn. `/everterra_survival` hiển thị trạng thái. |
| Performance | Mỗi người chơi có tối đa một phép cập nhật mỗi 20 tick, chỉ đọc biome hiện tại. |
| Validation | `runPhysiologyDiagnostics` kiểm tra tải nhiệt, khát, hồi phục, ngâm nước và mã hóa save. |

**Giới hạn:** Biến mô phỏng dùng thang gameplay. Nhiệt độ cơ thể theo đơn vị vật lý, bệnh tật và dinh dưỡng dài hạn chưa được mô hình hóa.

## Part 43 — Agriculture & Crop Systems

**Trạng thái:** Gradle và diagnostics đạt. Trên Minecraft, 1.024 random tick cùng seed cho 179 lần lúa mì tăng tuổi ở đất khỏe và 74 lần ở đất suy giảm. Sau mở lại save, ô đất vẫn hiện độ phì 26%, độ ẩm 7/7 và cây cuối là lúa mì. Xem `build/freshwater-world-12345-soil-a/logs/planting.log` và `latest.log` cùng thư mục. Pack `everterra_next:agriculture` bật riêng.

**Nguồn:** Không tìm thấy nghiên cứu hoặc repo riêng Part 43 trong workspace. Tham chiếu [USDA NRCS về luân canh và chất lượng đất](https://www.nrcs.usda.gov/sites/default/files/2022-09/Conservation_Crop_Rotation_328_CPS.pdf#page=1). Công thức sinh trưởng và lịch sử thu hoạch được viết mới cho EverTerra.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Độ ẩm, nhiệt và lịch sử canh tác ảnh hưởng tốc độ sinh trưởng. Luân canh làm giảm suy giảm độ phì so với trồng lặp lại. |
| System Design | Mô hình đất thuần tách khỏi callback thu hoạch và random tick cây vanilla. |
| Data Architecture | Attachment chunk lưu độ phì, cây gần nhất và tick thu hoạch theo ô đất. |
| System Interactions | Đọc độ ẩm farmland và nhiệt biome, vẫn dùng ánh sáng, tuổi cây và tăng trưởng vanilla sau khi qua điều kiện đất. |
| Simulation Model | Cây thu hoạch làm giảm độ phì, hồi theo thời gian. Chỉ hạn chế xác suất tại tick gốc. |
| Minecraft Implementation | Hỗ trợ lúa mì, cà rốt, khoai tây và củ dền khi pack bật. `/everterra_soil` đọc ô farmland. |
| Performance | Không thêm vòng quét đất. Lấy dữ liệu khi cây được tick hoặc thu hoạch. |
| Validation | `runSoilDiagnostics` kiểm tra luân canh, hồi phục đất, độ ẩm, nhiệt và mã hóa dữ liệu. |

**Giới hạn:** Dùng một chỉ số độ phì. Chưa có tầng đất, từng chất dinh dưỡng hay mạng tưới.

## Part 44 — Animal Husbandry & Domestication

**Trạng thái:** Gradle và `runBondDiagnostics` đạt. Bài thử Minecraft seed 12345 dùng tương tác gốc để cho bò ăn ba phần lúa mì, đạt tin cậy 3/3. Tương tác cúi + tay không bật chế độ đi theo. Mã NBT giữ nguyên người chăm, độ tin cậy và trạng thái khi đọc lại. Xem `build/freshwater-world-12345-bond-a/logs/latest.log`.

**Nguồn:** Không tìm thấy nghiên cứu hoặc repo riêng Part 44 trong workspace. Tham chiếu [FAO về chăm sóc và hành vi tự nhiên của vật nuôi](https://www.fao.org/4/ba0027e/ba0027e00.pdf#page=39). Cơ chế ba lần cho ăn và chế độ đi theo là quy tắc gameplay viết mới.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Chăm sóc lặp lại hình thành liên kết ở vật nuôi. |
| System Design | Mô hình liên kết dành cho hệ vật nuôi, dùng thao tác cho ăn và điều hướng vanilla. |
| Data Architecture | UUID người chăm, số lần tin cậy và chế độ đi theo lưu trên thực thể. |
| System Interactions | Mượn chu kỳ cho ăn gốc và ưu tiên trạng thái sinh sản, bị dắt hoặc đang chở. |
| Simulation Model | Ba lần cho cùng một người chăm để thiết lập liên kết. Người khác cho ăn sẽ không đổi chủ đã thiết lập. |
| Minecraft Implementation | Pack `everterra_next:husbandry` hỗ trợ bò, cừu, lợn và gà. Cúi + tay không để chọn đi theo hoặc thả tự do. |
| Performance | Tối đa tám vật nuôi gần mỗi người chăm được điều hướng mỗi 40 tick. |
| Validation | Mô hình và tương tác máy chủ đã đạt. Chưa đo hành vi đi theo dài hạn với client thật. |

## Part 45 — Forestry & Natural Resource Management

**Trạng thái:** Build, bộ kiểm tra hồi quy và Minecraft đạt. Hai gốc được ghi nhận qua callback khai thác, cả hai chưa đến kỳ nên chưa mọc. Sau khi mở lại save, hai mục hàng đợi được đọc lại. Ở mốc đến kỳ mô phỏng, cây non mọc tại vị trí còn trống và giữ nguyên khối đá ở vị trí đã bị chiếm. Xem `build/freshwater-world-12345-forest-a/logs/harvest.log` và `latest.log` cùng thư mục.

**Nguồn:** Không tìm thấy nghiên cứu hoặc repo riêng Part 45 trong workspace. Dùng [US Forest Service về tái sinh từ nguồn hạt](https://www.fs.usda.gov/rm/pubs_series/rmrs/proc/rmrs_p080.pdf#page=175) và mẫu dữ liệu chunk đã dùng ở Part 43. Điều kiện ghi nhận gốc cây, khoảng đợi và cách bảo vệ ô xây dựng được viết cho EverTerra.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Để lại tiềm năng tái sinh khi cây có nguồn tán sống và nền phù hợp. |
| System Design | Tách ghi nhận thu hoạch khỏi xử lý tái sinh theo chu kỳ. |
| Data Architecture | Hàng đợi lưu trong attachment từng chunk, có loại cây và tick đến hạn. |
| System Interactions | Đọc loại gỗ, tán, đất và ánh sáng gốc, với `mob_griefing` điều khiển thay đổi block. |
| Simulation Model | Đợi 6.000 tick. Hủy yêu cầu nếu ô đến hạn bị chiếm hoặc nền không phù hợp. |
| Minecraft Implementation | Pack `everterra_next:forestry` hỗ trợ sồi, bạch dương, vân sam, gỗ rừng và keo. `/everterra_forest` báo số điểm đang đợi trong chunk. |
| Performance | Tối đa 64 điểm/chunk và một điểm xử lý mỗi 200 tick trong vùng đã tải quanh người chơi. |
| Validation | Kiểm tra thật trong game với hai gốc đất, kết quả trước/sau mở lại save, cây non và ô xây được bảo vệ. |

## Part 46 — Mining, Minerals & Material Processing

**Trạng thái:** Build và bộ kiểm tra hồi quy đạt. Minecraft seed 12345 báo cụm đồng DENSE với 3/6 mặt, gồm quặng deepslate qua biên chunk. Máy chủ chế tạo tinh quặng từ đầu vào thật và lò cao cho hai thỏi đồng. Xem `build/freshwater-world-12345-mining-a/logs/latest.log`.

**Nguồn:** Đọc `tectonic_sample_api.txt` và API `TectonicPlateGenerator` để đối chiếu quy mô địa lý. Khảo sát Minecraft hiện đọc quặng native, vì cảnh quan kiến tạo EverTerra chưa làm nguồn đặt quặng cho Minecraft. Tham chiếu [USGS về khai thác, tuyển và luyện đồng](https://www.usgs.gov/centers/national-minerals-information-center/copper-statistics-and-information). Công thức chế tạo và luyện cho gameplay viết mới.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Phân biệt khảo sát, tuyển và luyện đồng. |
| System Design | Khảo sát chỉ đọc trạng thái quặng. Chế biến dùng công thức vanilla. |
| Data Architecture | Ánh xạ các biến thể quặng sang ba nhóm đồng, sắt và vàng. |
| System Interactions | Lò cao vanilla nhận tinh quặng chế tạo từ đồng thô và đá lửa. |
| Simulation Model | Số mặt quặng tiếp xúc cấp nhãn cho mẫu cục bộ; chưa suy ra trữ lượng. |
| Minecraft Implementation | Pack `everterra_next:mining`, `/everterra_assay`, công thức và mở khóa công thức. |
| Performance | Đọc tối đa sáu láng giềng đã tải mỗi lần khảo sát. |
| Validation | Minecraft xác nhận kết quả qua biên chunk và hai thỏi đầu ra. |

## Part 47 — Construction & Structural Physics

**Nguồn:** Không tìm thấy nghiên cứu hoặc repo riêng Part 47 trong workspace. Đối chiếu API khối và lịch tick Minecraft, cùng [OpenStax về statics](https://openstax.org/books/college-physics-ap-courses/pages/9-4-applications-of-statics-including-problem-solving-strategies). Giới hạn nhịp và quy tắc tìm điểm tựa được viết cho gameplay.

**Trạng thái:** `build test` đạt trên JDK 25. Máy chủ thử dùng seed 12345 và 42 xác nhận nhịp dài sáu bước qua biên chunk ổn định, khối thứ bảy mất điểm tựa. Sau khi lưu và tải lại seed 42, tháo chân nhịp làm khối hai bên rơi và có vật phẩm để nhặt. Xem `build/freshwater-world-42-spans-c/logs/placement.log` và `latest.log`. Chưa đo tải cho công trình với rất nhiều nhịp cùng đổ.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Điểm tựa và đường liên kết là điều kiện ổn định của nhịp trong game. |
| System Design | Chỉ khối nhịp mới có vật lý tùy chọn. |
| Data Architecture | Block state và tick hẹn lưu qua Minecraft. |
| System Interactions | Mặt trên vững làm điểm tựa. Đồng Part 46 dùng được trong công thức nhịp. |
| Simulation Model | Tìm liên kết ngang tối đa sáu bước, hoãn nếu chunk chưa tải có thể chứa điểm tựa. |
| Minecraft Implementation | Pack `everterra_next:construction` thêm công thức, khối và vật phẩm nhịp. |
| Performance | Chỉ xét nhịp khi khối lân cận đổi hoặc tick hoãn đến hạn, tối đa 85 ô mỗi lần tìm. |
| Validation | Hai seed, biên chunk, khối quá tầm, mở lại save, tháo chân nhịp và vật phẩm rơi. |

## Part 48 — Settlements & Civilization

**Nguồn:** Không tìm thấy dữ liệu hoặc repo riêng Part 48. Đọc mã attachment của `ForestWorld`, tài liệu [Minecraft về điểm hẹn làng](https://www.minecraft.net/en-us/article/village---pillage-out-java-) và [FAO về dự trữ lương thực](https://www.fao.org/4/w4979e/w4979e05.htm). Đăng ký làng và kho khẩu phần là gameplay mới.

**Trạng thái:** Gradle và bài thử máy chủ seed 12345 đạt. Ba ổ bánh được trừ khỏi tay và ghi vào kho. Hai dân làng ở hai phía biên chunk nhận hai khẩu phần theo sổ kho. Sau khi mở lại save, một ổ còn lại được đọc đúng, kỳ sau kho về 0 và báo thiếu một khẩu phần. Xem `build/freshwater-world-12345-settlement-c/logs/deposit.log` và `latest.log`.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Tách dự trữ, dân số và thiếu hụt theo kỳ. |
| System Design | Điểm dân cư đăng ký rõ ràng, gắn với tọa độ chuông vanilla. |
| Data Architecture | Kho, kiểm kê, thiếu hụt và hạn kế tiếp lưu theo dimension. |
| System Interactions | Dân làng vanilla được kiểm kê. Bánh mì trồng và chế tạo được dùng làm lương thực. |
| Simulation Model | Một khẩu phần mỗi dân làng mỗi 1.200 tick. Dời kiểm kê tới khi đủ chunk và thực thể vùng được tải. |
| Minecraft Implementation | Pack `everterra_next:settlements`, `/everterra_settlement`, cúi người dùng bánh mì lên chuông. |
| Performance | Tối đa 128 điểm mỗi dimension, kiểm tra đến hạn mỗi 20 tick. |
| Validation | Kiểm tra trên hai phía biên chunk và theo dõi save thử. Mô hình chưa phát lương vật phẩm cho dân làng hoặc thay AI. |

## Part 49 — Human Environmental Impact

**Nguồn:** Không tìm thấy dữ liệu hoặc repo riêng Part 49. Đọc đường lấy mẫu `FreshwaterPopulation`, `MarineWorld` và [EPA về ảnh hưởng của trầm tích đến sinh cảnh thủy sinh](https://www.epa.gov/caddis/sediments). Chỉ số áp lực, suy giảm và ngưỡng tuyển bổ sung là giá trị gameplay.

**Trạng thái:** Build và 10 diagnostics hồi quy trên JDK 25 đạt. Máy chủ seed 42 ghi 8/24 sau bốn lần phá đất bờ. Áp lực nằm ở chunk nhận nước bên kia biên và vẫn còn khi mở lại save. Sau khi chạy thêm 1.720 tick, áp lực về 0 và khảo sát chuyển sang cho phép tuyển bổ sung. Xem `build/freshwater-world-42-sediment-b/logs/disturbance.log` và `latest.log`. Kiểm tra này xác nhận điều kiện sinh cảnh, còn kiểm tra cư dân thủy sinh mới dùng Part 52.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Xáo trộn đất gần nước làm tăng áp lực trầm tích lên sinh cảnh. |
| System Design | Environmental Impact sở hữu dữ liệu. Ecosystem đọc điều kiện tuyển bổ sung. |
| Data Architecture | Chunk nhận nước lưu chỉ số áp lực, cao độ và tick ghi nhận. |
| System Interactions | Khai thác vật liệu bờ trong sinh tồn tác động lên tuyển bổ sung EverTerra nước ngọt, biển và cửa sông. |
| Simulation Model | Hai đơn vị mỗi lần phá, tối đa 24. Mất một đơn vị mỗi 200 tick, ngưỡng giới hạn là 8. |
| Minecraft Implementation | Pack `everterra_next:human_impact` và `/everterra_sediment`. |
| Performance | Một sự kiện dò tối đa năm mặt đã tải. Suy giảm tính khi đọc, không quét chunk định kỳ. |
| Validation | Nước nhận tác động qua biên chunk và giảm về 0 sau khi tải lại. Chưa có truyền tải hạ lưu. |

## Part 50 — Unified World Data Architecture

**Nguồn:** Không tìm thấy dữ liệu hoặc repo riêng Part 50. Dùng `GeographyEngine`, `GeographySeed`, `HydrologyRegion` và API chunk Minecraft làm nguồn sở hữu hiện có. Ranh giới lớp theo kiến trúc được mô tả trong yêu cầu.

**Trạng thái:** `build test runCoastalEcologyDiagnostics runMarineEcologyDiagnostics runFreshwaterEcologyDiagnostics` đạt trên JDK 25. Máy chủ seed 12345 trả đúng địa chỉ tại x=-1, x=0 và x=4096. Kiểm tra Nether giữ đúng dimension và mực biển. Truy vấn xa trả về chưa tải và lệnh Minecraft xác nhận chunk vẫn chưa tải. Xem `build/freshwater-world-12345-worlddata-a/logs/latest.log`.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Kết quả gắn tọa độ, tỷ lệ không gian và thời điểm lấy mẫu. |
| System Design | GeographyEngine sở hữu mô hình tĩnh. WorldData điều phối truy cập chỉ đọc Minecraft. |
| Data Architecture | Địa chỉ có dimension, block, chunk và vùng 32×32 chunk. Trạng thái động vẫn thuộc từng module. |
| System Interactions | Khảo sát quặng, kết cấu, khu dân cư, trầm tích và ven bờ dùng chung đường đọc chunk. |
| Simulation Model | Một ảnh chụp sống có tick, mực biển và trạng thái block có thể chưa quan sát được. |
| Minecraft Implementation | `/everterra world` và API server chỉ đọc. |
| Performance | Một lần tra chunk đã tải cho ảnh chụp. Không tạo ticket hoặc cache trạng thái động. |
| Validation | Biên âm/dương, phân vùng, hai dimension và kiểm tra không tự tải chunk. Địa chỉ vùng hiện chưa chạy phép tổng hợp. |

## Part 51 — Global Time & Simulation Scheduling

**Nguồn:** Không tìm thấy tài liệu hoặc repo riêng Part 51. Đọc các callback `END_LEVEL_TICK` và hợp đồng thời gian trong Minecraft 26.3. Lịch trung tâm giữ chu kỳ thực tế của các module.

**Trạng thái:** Build và 10 diagnostics hồi quy đạt. Trên seed 42, đặt giờ Overworld thành 18.000 chỉ làm game tick tăng từ 158 đến 169 theo thời gian thực. Nether có lịch riêng theo phạm vi module. Mở lại save khôi phục game tick và khu dân cư tiếp tục kiểm kê. Xem `build/freshwater-world-42-scheduler-b/logs/before-restart.log` và `latest.log`.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Thời gian trôi của mô phỏng khác với giờ ngày đêm đặt bằng lệnh. |
| System Design | Một callback dispatch các module theo chu kỳ và dimension đã đăng ký. |
| Data Architecture | Dùng game tick Minecraft đã lưu. Mỗi module giữ hạn riêng. |
| System Interactions | Thủy sinh chạy ở Overworld; sinh tồn, chăn nuôi, rừng và khu dân cư có thể chạy ở các dimension khác. |
| Simulation Model | Chạy tại bội số chu kỳ, tôn trọng tick freeze và tiếp tục từ tick đã lưu. |
| Minecraft Implementation | `/everterra simulation` hiển thị lịch; đăng ký qua Fabric. |
| Performance | Vòng lặp duyệt số job cố định; giữ chu kỳ riêng của từng module. |
| Validation | Đổi giờ, kiểm tra Nether, lưu và tải lại, quan sát kho tiếp tục tiêu thụ. |

## Part 52 — Cross-System Interactions

**Nguồn:** Không tìm thấy tài liệu hoặc repo riêng Part 52. Tái dùng sự kiện phá block và dữ liệu áp lực Part 49, khảo sát tán sống của `ForestWorld` và thời tiết native. [USDA NRCS về đai thực vật ven nước](https://www.nrcs.usda.gov/sites/default/files/2022-09/Riparian_Forest_Buffer_391_CPS_10_2020.pdf#page=1). Quy tắc mưa, che phủ và các đơn vị mô phỏng được viết cho EverTerra.

**Trạng thái:** Build và diagnostics thủy sinh đạt. Trong Minecraft seed 12345, bốn lần đào tạo 8 đơn vị khi trời quang, 12 khi mưa ở bờ trống và 8 khi mưa ở bờ có cỏ. Nhánh tuyển bổ sung cá hồi cửa sông chặn khi áp lực cao rồi sinh cá hồi khi áp lực giảm. Xem `build/freshwater-world-12345-cross-system-a/logs/latest.log`.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Mưa tăng vận chuyển trầm tích; che phủ ven bờ giúp giữ lại trầm tích. |
| System Design | Khí hậu và che phủ cung cấp quan sát để module trầm tích quyết định tải. |
| Data Architecture | Quản lý rừng sở hữu cách nhận diện che phủ; chunk nhận nước lưu áp lực. |
| System Interactions | Mưa và thảm thực vật tác động lên trầm tích, rồi tuyển bổ sung thủy sinh. |
| Simulation Model | Mưa cộng một đơn vị và che phủ giảm một đơn vị cho mỗi lần đào. |
| Minecraft Implementation | Dùng thời tiết, cỏ, tán sống và sự kiện phá block thật. |
| Performance | Chỉ đọc che phủ khi đã tìm thấy mặt nước tiếp nhận. |
| Validation | So sánh ba kịch bản và quan sát cá hồi. Chưa có mô hình vận chuyển trầm tích liên vùng. |

## Part 53 — World Persistence & Historical Evolution

**Nguồn:** Các attachment của `SettlementWorld`, `ForestWorld` và `SedimentWorld`, cùng [hướng dẫn Fabric về lưu dữ liệu đính kèm](https://docs.fabricmc.net/develop/serialization/data-attachments). Không tìm thấy tài liệu hoặc repo riêng Part 53. Nhật ký giới hạn và bộ lọc vùng được viết cho EverTerra.

**Trạng thái:** Build và bài thử Minecraft seed 12345 đạt. Mở lại save giữ nguyên mốc đăng ký chuông tick 68. Nhật ký sau đó nhận mốc thiếu khẩu phần tick 1520. Vùng (0, 0) tìm thấy sự kiện, vùng (-1, 0) trả rỗng. Xem `build/freshwater-world-12345-history-a/logs/history-before-restart.log` và `latest.log`.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Các quan sát theo thời gian giúp phát hiện thay đổi về thiếu hụt, tái sinh và áp lực sinh cảnh. |
| System Design | Module giữ trạng thái hiện tại. History giữ các mốc biến động. |
| Data Architecture | Attachment theo dimension, schema phiên bản 1, tick và vị trí theo block. |
| System Interactions | Nhận sự kiện kho, tái sinh rừng và lúc áp lực trầm tích vượt ngưỡng. |
| Simulation Model | Ghi theo sự kiện thay vì lấy mẫu mọi tick. |
| Minecraft Implementation | `/everterra history` và `/everterra history regional`. |
| Performance | Tối đa 128 sự kiện mỗi dimension; hiển thị tối đa tám gần nhất. |
| Validation | Khôi phục mốc cũ và ghi mốc mới sau tải lại. Không tái dựng toàn bộ lịch sử từ nhật ký cuốn. |

## Part 54 — Multi-Scale Simulation

**Nguồn:** `continental-terrain-reworked/regional-summary.csv` cho ví dụ tổng hợp địa hình. Tái dùng địa chỉ vùng Part 50 và kiểm kê Part 48. Không tìm thấy nghiên cứu hoặc repo riêng Part 54. Tổng hợp động và chỉ số bao phủ là phần mới.

**Trạng thái:** `build test` và Minecraft seed 42 đạt. Chunk (0, 0) và vùng (0, 0) ghi một điểm, hai dân làng và một ổ bánh. Vùng (1, 0) có điểm thứ hai. Cấp toàn thế giới ghi hai điểm và hai dân làng. Xem `build/freshwater-world-42-population-scale-a/logs/latest.log`.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Các tầng tổng hợp dùng cùng đơn vị và có mốc quan sát. |
| System Design | Settlement sở hữu kiểm kê, Simulation chỉ tổng hợp. |
| Data Architecture | Ảnh chụp tạm theo chunk, vùng và dimension. |
| System Interactions | Lịch Part 51 cập nhật tổng từ kiểm kê Part 48 và địa chỉ Part 50. |
| Simulation Model | Quy cư dân về chunk của chuông; đếm số chuông đã tải riêng. |
| Minecraft Implementation | `/everterra scale local`, `regional`, `global`. |
| Performance | Mỗi 200 tick đọc tối đa 128 điểm mỗi dimension; không tạo ticket tải chunk. |
| Validation | Hai khu dân cư thuộc hai vùng; kiểm tra tổng có tính cộng được. Hiện mới tổng hợp khu dân cư. |

## Part 55 — Minecraft Integration & Mod Compatibility

**Nguồn:** Đối chiếu `fabric.mod.json`, các pack tùy chọn và [tài liệu Fabric về gamerule](https://docs.fabricmc.net/develop/game-rules). Không tìm thấy dữ liệu hoặc repo riêng Part 55.

**Trạng thái:** Build và máy chủ seed 42 đạt. Một data pack ngoài thêm bánh quy vào tag khẩu phần. Người thử nạp được ba bánh. Game vẫn giữ nguyên một khẩu phần còn lại sau 1.240 tick tạm dừng và giữ gamerule khi mở lại save. Bật lại cho phép kỳ kiểm kê kế tiếp chạy. Xem `build/freshwater-world-42-compat-a/logs/compat-initial.log` và `latest.log`.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Giữ nguyên quy tắc mô hình khi đổi cấu hình tích hợp. |
| System Design | Data pack điều khiển nội dung, gamerule điều khiển tick EverTerra theo lịch. |
| Data Architecture | ID theo namespace, tag native, gamerule lưu trong thế giới. |
| System Interactions | Pack ngoài có thể mở rộng tag; hệ theo sự kiện giữ hợp đồng riêng. |
| Simulation Model | Tạm dừng và tiếp tục các tác vụ định kỳ. |
| Minecraft Implementation | `/everterra integration` và `everterra_next:simulation_ticks`. |
| Performance | Một lần đọc gamerule trước vòng dispatch. |
| Validation | Chồng data pack ngoài, kiểm tra tạm dừng và tải lại. Chưa thử với modpack bên thứ ba. |

## Part 56 — Performance Optimization

**Nguồn:** `CoastalEcology`, `CoastalWorld`, diagnostics bờ biển và benchmark JDK 25. `V56_DIAGNOSTIC_SOURCE.txt` là nguồn thí nghiệm đảo phiên bản V56, không phải báo cáo hiệu năng Part 56. Không tìm thấy dữ liệu hoặc repo riêng Part 56.

**Trạng thái:** Build và diagnostics bờ biển/cá hồi đạt. Benchmark mô hình dùng 20.000 mẫu mỗi lượt, một lượt nóng máy và ba lượt đo. Checksum giữ 414749.720723. Từ 27.040 byte cấp phát/mẫu xuống 64 byte, trung vị từ 15,79 xuống 12,86 µs/mẫu. Xem `build/coastal-perf/baseline.txt` và `optimized.txt`. Đây là đo hàm mô hình trên máy này.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Giữ nguyên đường nước, độ mặn, pha triều và điều kiện tuyển bổ sung. |
| System Design | Tái dùng bộ nhớ làm việc theo luồng, có vùng riêng cho phép gọi lồng. |
| Data Architecture | Không thêm dữ liệu lưu. Trạng thái tìm đường được đặt lại mỗi lượt. |
| System Interactions | Bộ lấy mẫu Minecraft tái dùng một tọa độ cục bộ trong vòng khảo sát. |
| Simulation Model | Duyệt BFS giữ thứ tự và bán kính cũ. |
| Minecraft Implementation | Khảo sát và tuyển bổ sung dùng cùng đường lấy mẫu tối ưu. |
| Performance | Giảm cấp phát trong benchmark, chưa đo TPS máy chủ đông người chơi. |
| Validation | So sánh checksum, biên chunk, phép gọi lồng và chặn đường nước. |

## Part 57 — Scientific Validation & Diagnostics

**Nguồn:** Các diagnostics thủy văn, biển, sinh tồn, nông nghiệp và chăn nuôi đã có. `V57_result.txt` thuộc thí nghiệm đảo V57. Không tìm thấy nghiên cứu hoặc repo riêng Part 57.

**Trạng thái:** `gradlew.bat --offline build validateWorldSimulation` đạt trên JDK 25, gồm 11 nhiệm vụ diagnostic. Bộ đối chiếu mới thử 192 mặt cắt từ seed 42, 12345 và 987654321.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Kiểm tra bảo toàn dòng chảy bằng bộ cũ và kiểm tra đường nước, miền độ mặn, phản ứng với triều bằng bộ mới. |
| System Design | Một tác vụ Gradle tổng hợp; bộ đối chiếu dùng thuật toán độc lập với BFS chạy trong game. |
| Data Architecture | Seed và mặt cắt tổng hợp có thể tái tạo. |
| System Interactions | Kiểm thử hồi quy từ khí hậu, thủy văn, thủy sinh tới đất canh tác và sinh vật. |
| Simulation Model | So sánh khoảng cách tới nguồn và waypoint với nghiệm bằng quét lặp. |
| Minecraft Implementation | Đường tính được kiểm tra tiếp qua bài thử máy chủ Part 58. |
| Performance | Tách kiểm chứng nặng khỏi vòng chơi. |
| Validation | Ba seed và 192 mặt cắt. Dữ liệu tổng hợp kiểm tra tính nhất quán, chưa hiệu chuẩn bằng quan trắc. |

## Part 58 — Full World Simulation Integration

**Nguồn:** Tái dùng `WorldData`, `AquaticSimulation`, `SettlementWorld`, lịch và các bài thử Minecraft trước đó. Đối chiếu `PART35_FRESHWATER_WORLDGEN.md`. `V58_result.txt` là thí nghiệm đảo V58. Không tìm thấy tài liệu hoặc repo riêng Part 58.

**Trạng thái:** `gradlew.bat --offline build validateWorldSimulation` đạt trên JDK 25. Máy chủ Minecraft 26.3 chạy đủ mười pack trên seed 12345 và chạy cấu hình mặc định trên seed 42. Ở cấu hình đầy đủ, hai lệnh khảo sát thủy văn chạy, trầm tích chặn rồi cho phép cá hồi cửa sông, lò cao cho hai thỏi đồng, nhịp chịu lực nối qua biên chunk và hai dân làng nhận khẩu phần. Sau khi mở lại, kho, nhịp, sản phẩm lò và lịch sử vẫn có trên save thử. Lượt chạy từ JAR xác nhận nước thực tại (68, 81, -58) và hash chunk (4, -4) trùng với một thế giới mới khác cùng seed.

| Tiêu chí | Đầu ra kiểm chứng |
|---|---|
| Scientific Foundation | Quan sát mực biển, độ mặn, tác động trầm tích và dân số trong cùng context có tick. |
| System Design | Integration phối hợp các module qua API hiện có; mỗi module giữ mô hình và dữ liệu của mình. |
| Data Architecture | Ghép địa chỉ dimension/chunk/vùng, ảnh chụp sống và trạng thái lịch. Lưu theo module qua cơ chế Minecraft/Fabric. |
| System Interactions | Sinh cảnh nước ngọt và biển, áp lực trầm tích, dân cư, chế biến đồng và nhịp hoạt động trong cùng thế giới. |
| Simulation Model | Tác vụ định kỳ dùng chung lịch; chỉ đọc chunk đã tải trong khảo sát trực tiếp. |
| Minecraft Implementation | `/everterra overview`, mười pack độc lập và JAR `build/libs/everterra-next-1.0.0.jar`. |
| Performance | Kế thừa chu kỳ giới hạn và tối ưu khảo sát coastal Part 56. Chưa đo tải máy chủ nhiều người chơi. |
| Validation | Máy chủ có và không có pack tùy chọn, tái sinh cùng seed, kiểm tra biên chunk và mở lại save. |

**Nhật ký:** `build/freshwater-world-12345-full-sim-a/logs/initial.log` và `latest.log` cho bài thử đầy đủ và đọc lại. `build/freshwater-world-42-full-sim-baseline/logs/latest.log` cho cấu hình mặc định. `build/freshwater-world-12345-full-sim-jar/logs/` cho JAR đã đóng gói.

**Hồi quy địa hình**  
`gradlew.bat --offline runOceanTerrainIntegrationDiagnostics runGeographyMorphologyIntegrationDiagnostics` đạt. Ba seed qua kiểm tra đại dương và kiến tạo, với 0 sai lệch tích hợp và 0 mẫu đại dương không hợp lệ. Báo cáo ghi riêng các điểm đất thấp hơn mực biển. Xem `build/part58-geography-regression.txt`.

**Giới hạn:** Bài thử dùng máy chủ với các fixture và callback Minecraft, chưa kiểm tra giao diện client hay modpack bên thứ ba. Tổng hợp động ba quy mô hiện áp dụng cho khu dân cư. Các thông số gameplay thủy sinh, trầm tích và sinh tồn chưa hiệu chuẩn bằng dữ liệu quan trắc. Không mở save đang chơi. Tài liệu gốc mang tiêu đề **EVERTERRA SERIES MASTER PROJECT ARCHITECTURE** chưa được tìm thấy; ranh giới module và bốn lớp theo mô tả trong yêu cầu.

## Alpha 1 — Kiểm thử chơi thử

Minecraft client 26.3 chạy bằng JDK 25 và nạp JAR đã đóng gói. Hai save mới seed 12345 tách cấu hình mặc định và đủ mười pack. Cả hai qua tải vùng mới, đặt khối và mở lại save. Lượt bật pack xác nhận nhịp chịu lực, nạp bánh mì trong Survival, rồi khôi phục nhịp và kho sau khi lưu. Máy chủ chuyên dụng qua kịch bản đo tải chunk và tick ở hai cấu hình. Không mở save đang chơi.

Mã runtime giữ nguyên. Bản phát hành alpha, hướng dẫn và backlog nằm trong `Output/alpha/`. Chi tiết hiệu năng, lỗi native chập chờn, giới hạn multiplayer và các bước chơi tay nằm trong `Output/alpha/KIEM_THU.md`.
