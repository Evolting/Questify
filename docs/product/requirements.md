# Yêu cầu sản phẩm Questify — MVP

> Trạng thái: Luật nghiệp vụ MVP và cơ chế trao thưởng bất đồng bộ đã chốt. Nguồn: `README.md`, `AGENTS.md` và phạm vi MVP đã thống nhất.

## 1. Mục tiêu

Questify giúp người dùng quản lý thói quen và công việc cá nhân dưới dạng Quest. Việc hoàn thành Quest tạo phản hồi tức thì thông qua XP và Gold; XP thể hiện tiến trình lên cấp, còn Gold dùng để đổi phần thưởng do người dùng tự đặt.

## 2. Phạm vi MVP

MVP gồm bốn nhóm chức năng:

1. Tạo và hoàn thành Quest.
2. Nhận XP và theo dõi cấp độ.
3. Nhận và theo dõi Gold.
4. Tạo và đổi phần thưởng cá nhân bằng Gold.

MVP chỉ hỗ trợ Quest một lần (`ONCE`). Lịch lặp lại, Guild, bảng xếp hạng, đánh Boss và các tính năng xã hội thuộc giai đoạn sau.

## 3. Thuật ngữ

| Thuật ngữ | Ý nghĩa |
| --- | --- |
| Quest | Thói quen hoặc công việc mà người dùng muốn hoàn thành. |
| Lần hoàn thành | Một lần người dùng đánh dấu Quest đã hoàn tất. |
| XP | Điểm kinh nghiệm nhận được khi hoàn thành Quest. |
| Level | Cấp độ thể hiện tiến trình tích lũy XP. |
| Gold | Đơn vị thưởng nhận cùng XP và dùng để đổi phần thưởng. |
| Phần thưởng | Hoạt động hoặc lợi ích ngoài đời do người dùng tự định nghĩa, có giá bằng Gold. |

## 4. Yêu cầu chức năng

### Quest

| ID | Yêu cầu |
| --- | --- |
| Q-01 | Người dùng có thể tạo Quest với tên, độ khó Dễ / Trung bình / Khó và danh mục như học tập, thể chất hoặc tài chính. |
| Q-02 | Người dùng tạo Quest một lần với ngày thực hiện xác định. Hệ thống tự đặt `recurrenceRule = ONCE` và tạo đúng một instance; giao diện và API MVP không cho chọn hoặc thay đổi lịch lặp (BR-18). |
| Q-03 | Người dùng đánh dấu hoàn thành Quest qua bước xác nhận bắt buộc (BR-16). Giao diện phản hồi sau khi lưu thành công; XP/Gold cập nhật bất đồng bộ sau khi sự kiện được xử lý. |

### XP và Level

| ID | Yêu cầu |
| --- | --- |
| XP-01 | Hoàn thành Quest giúp người dùng nhận XP theo độ khó của Quest. |
| XP-02 | Ứng dụng hiển thị XP và tiến trình lên cấp của người dùng. |
| XP-03 | Ngưỡng XP của mỗi Level tuân theo công thức ở mục 5. |
| XP-04 | Giữ chuỗi ngày hoàn thành liên tục sẽ nhận thưởng XP và Gold bổ sung tại các mốc quy định ở mục 5. |

### Gold và phần thưởng

| ID | Yêu cầu |
| --- | --- |
| G-01 | Hoàn thành Quest giúp người dùng nhận Gold cùng với XP. |
| G-02 | Ứng dụng hiển thị số dư Gold của người dùng. |
| R-01 | Người dùng có thể tự tạo phần thưởng ngoài đời và đặt giá bằng Gold. |
| R-02 | Người dùng có thể dùng Gold để đổi phần thưởng đã tạo khi đủ Gold. |
| R-03 | Ứng dụng hiển thị lịch sử các lần đổi phần thưởng. |

## 5. Luật nghiệp vụ đã xác định

| ID | Luật |
| --- | --- |
| BR-01 | Ngưỡng XP để lên cấp: $MaxXP = 100 \times Level^{1.5}$. Không thay đổi công thức này khi chưa có yêu cầu rõ ràng. |
| BR-02 | Người dùng bắt đầu ở Level 1. Ngưỡng XP mỗi level được làm tròn xuống (`floor`); áp dụng cùng một cách làm tròn ở cả client và server. |
| BR-03 | XP tích lũy trong level hiện tại; khi đạt hoặc vượt ngưỡng của level thì lên cấp và **giữ phần XP dư** cho level kế tiếp. Một lần nhận XP có thể làm lên nhiều cấp liên tiếp nếu đủ. Ví dụ: Level 1 cần 100 XP, người dùng đạt 106 XP → lên Level 2 với 6 XP dư. |
| BR-04 | Một lần hoàn thành Quest hợp lệ tạo phần thưởng XP và Gold theo độ khó: Dễ = 10 XP / 2 Gold; Trung bình = 30 XP / 5 Gold; Khó = 100 XP / 15 Gold. |
| BR-05 | Mức thưởng XP và Gold chỉ phụ thuộc độ khó. Danh mục không làm thay đổi mức thưởng; danh mục chỉ dùng để phân loại và lọc Quest. |
| BR-06 | Giá của mỗi phần thưởng do người dùng đặt bằng Gold. |
| BR-07 | Chỉ cho phép đổi phần thưởng khi số dư Gold ≥ giá phần thưởng. Thiếu Gold thì chặn thao tác đổi. |
| BR-08 | Giao diện phải yêu cầu người dùng xác nhận trước khi đổi. Đổi thành công sẽ trừ Gold và ghi một bản ghi lịch sử đổi thưởng. |
| BR-09 | Lịch sử đổi thưởng là bất biến: không cho phép hoàn tác giao dịch đổi và không cho phép xóa bản ghi lịch sử. |

### Luật chuỗi ngày (Streak)

| ID | Luật |
| --- | --- |
| BR-10 | Ngày D hợp lệ khi có ít nhất một instance có `scheduled_date == D` và tất cả instance của ngày đó đều `COMPLETED`. Ngày trống hoặc còn instance chưa hoàn thành là ngày không hợp lệ. |
| BR-11 | Hệ thống chốt ngày D sau khi ngày đó kết thúc theo múi giờ người dùng (`D < today_local`). Khi chốt, ngày hợp lệ tăng `current_streak` thêm 1, ngày không hợp lệ đặt bộ đếm về 0. Các ngày được chốt theo thứ tự và mỗi ngày chỉ được tính một lần. |
| BR-12 | Khi chốt ngày, nếu `current_streak` đạt 3 thì ghi nhận +50 XP / +20 Gold. Nếu đạt 7 thì ghi nhận +200 XP / +100 Gold rồi đặt lại bộ đếm về 0 để bắt đầu chu kỳ mới. Mỗi mốc chỉ được trao một lần cho ngày đạt mốc, kể cả khi job chạy lại. |

### Luật xác định ngày và múi giờ

| ID | Luật |
| --- | --- |
| BR-13 | Mỗi instance có `scheduled_date` (kiểu DATE) là ngày lịch mà instance thuộc về, cố định lúc sinh instance. Ngày của instance cho luật chuỗi (BR-10..12) luôn là `scheduled_date`, không bao giờ tính lại. Khi hoàn thành, lưu thêm `completed_at` (UTC instant) chỉ để lưu vết, không dùng để quyết định ngày. |
| BR-14 | Hệ thống dùng `user_timezone` để tính `today_local` (ngày lịch hiện tại theo giờ người dùng). Dùng ngày này để xác định instance được phép hoàn thành (BR-21), instance quá hạn (BR-22) và ngày đã kết thúc để chốt Streak (BR-11). |
| BR-15 | Đổi `user_timezone` chỉ ảnh hưởng cách tính `today_local` từ lúc đổi trở đi. `scheduled_date` của các instance đã có không thay đổi; lịch sử chuỗi bất biến. |

### Luật hoàn thành Quest

| ID | Luật |
| --- | --- |
| BR-16 | Giao diện phải yêu cầu người dùng xác nhận trước khi đánh dấu hoàn thành Quest, kèm cảnh báo thao tác **không thể hoàn tác**. |
| BR-17 | Lần hoàn thành Quest là bất biến trong MVP: không hỗ trợ hoàn tác (undo). XP, Gold và chuỗi đã trao không bị thu hồi. Hoàn tác thuộc phạm vi phát triển giai đoạn sau. |

### Luật Quest một lần và instance

| ID | Luật |
| --- | --- |
| BR-18 | Quest được mô hình hóa thành `quest_template` (định nghĩa) và `quest_instance` (ngày thực hiện và trạng thái). Trong MVP, mỗi template có `recurrenceRule = ONCE` và đúng một instance với `scheduled_date` đã chọn; không hỗ trợ tạo lịch lặp. |
| BR-19 | Sau MVP: khi hỗ trợ Quest lặp lại, phải xác định ngày kết thúc hoặc số kỳ và giới hạn khoảng lặp tối đa 1 năm. Luật này chưa áp dụng cho Quest `ONCE` trong MVP. |
| BR-20 | Mọi instance được lên lịch trong ngày đều được xét theo BR-10. Trong MVP, mỗi Quest chỉ tạo một instance. |
| BR-21 | Chỉ cho phép hoàn thành instance có `scheduled_date == today_local`. Không cho hoàn thành sớm (instance tương lai) và không cho hoàn thành bù (instance quá hạn). |
| BR-22 | Sau khi ngày địa phương kết thúc, job nền chuyển các instance quá hạn còn `PENDING` sang `FAILED` trước khi chốt Streak cho ngày đó. Instance `FAILED` khiến ngày đó không hợp lệ theo BR-10. |
| BR-23 | Sửa hoặc xóa `quest_template` chỉ áp dụng cho các instance tương lai **chưa hoàn thành**. Instance đã hoàn thành là bất biến (BR-17). |
| BR-24 | Mỗi instance chỉ hoàn thành một lần. MVP không hỗ trợ hoàn thành nhiều lần trong một ngày (ví dụ "uống nước 3 lần"). |

## 6. Tình huống cần nghiệm thu

1. Người dùng tạo được Quest một lần với độ khó, danh mục và ngày thực hiện; hệ thống đặt `ONCE` và tạo đúng một instance. Giao diện/API không cho chọn lịch lặp.
2. Người dùng xác nhận rồi đánh dấu hoàn thành Quest. Sau khi transaction lưu Quest và sự kiện thưởng thành công, giao diện báo hoàn thành; không chờ Kafka hoặc `user-service`. XP/Gold có thể chưa đổi trong phản hồi này và cập nhật đúng mức sau khi `user-service` xử lý sự kiện (BR-04). Thao tác không thể hoàn tác.
3. Người dùng thấy XP, Level và số dư Gold hiện tại.
4. Người dùng tạo được phần thưởng có giá Gold; khi đủ Gold và xác nhận thì đổi thành công, Gold bị trừ và lịch sử ghi lại; khi thiếu Gold thì thao tác đổi bị chặn. Bản ghi lịch sử không thể hoàn tác hay xóa.
5. Hoàn thành toàn bộ Quest trong ngày chưa làm tăng Streak ngay. Sau khi ngày địa phương kết thúc, hệ thống chốt ngày và ghi nhận thưởng ở mốc 3 và 7 theo BR-12. Ngày trống hoặc có Quest chưa hoàn thành đặt Streak về 0. Chạy lại job cho cùng ngày không tính lại Streak hoặc trao thưởng lần nữa.
6. Người dùng đổi múi giờ: `scheduled_date` của các instance đã có không thay đổi và chuỗi quá khứ không thay đổi; chỉ cách tính `today_local` áp dụng múi giờ mới.
7. Người dùng tạo Quest cho một ngày trong tương lai: hệ thống chỉ sinh một instance cho ngày đó; yêu cầu tạo Quest lặp lại không được hỗ trợ trong MVP.
8. Người dùng không thể hoàn thành instance của ngày tương lai hay ngày đã qua; instance quá hạn chưa hoàn thành bị tự đóng và làm đứt chuỗi.
9. Kafka tạm gián đoạn khi hoàn thành Quest: trạng thái `COMPLETED` và sự kiện Outbox cùng được lưu. Kafka hoạt động lại thì job gửi sự kiện, người dùng nhận đúng một lần thưởng. Nếu transaction ghi Outbox thất bại, trạng thái Quest cũng rollback.
10. Kafka giao lại cùng một sự kiện, kể cả sau khi consumer đã commit nhưng chưa xác nhận offset: XP/Gold không tăng thêm. Nếu cộng thưởng thất bại, dấu vết xử lý cũng rollback để lần thử lại vẫn cộng được.
11. Hai yêu cầu hoàn thành cùng instance đến đồng thời hoặc gửi lại sau đó: chỉ một chuyển trạng thái và một sự kiện thưởng được tạo. Hai sự kiện thưởng khác nhau cùng đến không làm mất cập nhật số dư của nhau.
12. Job chốt Streak chạy lại hoặc chạy đồng thời: mỗi mốc chỉ tạo một lần thưởng. Publisher dừng sau khi Kafka nhận nhưng trước khi lưu `published_at`: lần gửi lại giữ nguyên `event_id`, consumer không cộng lại thưởng.
13. Job dọn Outbox chạy hằng ngày: chỉ xóa bản ghi đã gửi có `published_at` cũ hơn 7 ngày. Bản ghi chưa gửi, kể cả đã tồn tại hơn 7 ngày, vẫn được giữ. `processed_event` không bị tự động xóa trong MVP.

## 7. Quyết định còn mở

Các luật nghiệp vụ áp dụng cho MVP đã được chốt (mục 5); BR-19 được giữ để theo dõi giai đoạn sau. Lịch lặp lại, hoàn tác thao tác hoàn thành, hoàn thành nhiều lần trong ngày và các tính năng xã hội (Guild, bảng xếp hạng, Boss) thuộc giai đoạn sau.

Transactional Outbox + Idempotent Consumer và chính sách lưu sự kiện đã duyệt, xem [mvp-discussion.md](../architecture/mvp-discussion.md). Cần rà phần schema hạ tầng trước migration và cụ thể hóa HTTP/event contract trước khi viết adapter. Các việc này không chặn khung dự án hoặc domain Java thuần.
