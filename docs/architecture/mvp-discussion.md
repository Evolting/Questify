# Questify — Quyết định MVP và bước triển khai tiếp theo

Ghi chú bàn giao cập nhật ngày 22/12/2026. Cơ chế trao thưởng, chính sách lưu sự kiện và phạm vi Quest một lần cho MVP đã được duyệt. Đọc mục **Bước triển khai tiếp theo** để tiếp tục.

## Đã chốt

- MVP gồm Quest, XP, Gold và đổi thưởng. MVP bắt đầu với hai service Spring Boot độc lập: `quest-service` và `user-service`.
- MVP chỉ tạo Quest một lần: `QuestTemplate` mặc định `recurrenceRule = ONCE`, mỗi template có đúng một `QuestInstance`. Giao diện/API chưa cho chọn hoặc thay đổi lịch lặp.
- Hoàn thành Quest cần xác nhận vì thao tác không thể hoàn tác.
- `user-service` cấp UUID cố định cho tài khoản Questify. Danh tính OIDC (`iss` + `sub`) được liên kết với UUID này. Khi đổi nhà cung cấp đăng nhập, liên kết danh tính mới với tài khoản hiện có sau khi xác minh quyền sở hữu.
- `user-service` quản lý múi giờ. `quest-service` tra bản sao múi giờ theo UUID để tính ngày địa phương và xử lý Quest quá hạn. Phiên bản múi giờ bảo vệ bản sao khỏi các sự kiện đến sai thứ tự.
- Job của `quest-service` chốt Streak sau khi ngày địa phương kết thúc. Ngày hợp lệ có ít nhất một Quest instance và tất cả đều `COMPLETED`. Ngày trống hoặc có Quest chưa hoàn thành đặt chuỗi về 0. Job xử lý các ngày theo thứ tự và chỉ tính mỗi ngày một lần. Mốc 3 thưởng 50 XP và 20 Gold. Mốc 7 thưởng 200 XP và 100 Gold rồi bắt đầu chu kỳ mới.

UUID, múi giờ và luật Streak đã được ghi vào [thiết kế database](database-schema.md) và [yêu cầu sản phẩm](../product/requirements.md). [README](../../README.md) và [kiến trúc phần mềm](software-architecture.md) đã thống nhất MVP chạy hai service độc lập. [AGENTS.md](../../AGENTS.md) yêu cầu bước xác nhận khi hoàn thành Quest. `quest-service` tự khởi tạo `user_streak` khi nhận `UserTimezoneChangedEvent`; `user-service` chỉ ghi schema của mình. Tài liệu kiến trúc đã bổ sung sự kiện múi giờ, khóa chống trùng thưởng mốc và job chốt ngày sau auto-fail.

## Đã chốt — Cộng XP và Gold đúng một lần

**Đã duyệt:** Transactional Outbox + Idempotent Consumer. Quest báo hoàn thành sau khi transaction lưu thành công; số dư XP và Gold cập nhật sau khi `user-service` xử lý sự kiện. Không cam kết thời gian cập nhật cố định.

Ví dụ, hoàn thành một Quest mức Trung bình được 30 XP và 5 Gold:

1. **Transactional Outbox.** Trong cùng một giao dịch database, `quest-service` đánh dấu Quest `COMPLETED` và ghi sự kiện thưởng vào `quest.outbox_event`. Job gửi sự kiện thuộc chính service, đọc các bản ghi chưa gửi rồi gọi Kafka. Chỉ đánh dấu `published_at` sau khi Kafka xác nhận. Nếu gửi thất bại hoặc service dừng trước khi đánh dấu, job gửi lại cùng `event_id`. Tạo hồ sơ hoặc đổi múi giờ cũng ghi `UserTimezoneChangedEvent` vào `user.outbox_event` trong cùng transaction thay đổi hồ sơ.
2. **Idempotent Consumer.** `user-service` ghi `(consumer_name, event_id)` vào `user.processed_event` cùng giao dịch cộng XP và Gold. Khóa chính ngăn hai consumer instance xử lý trùng. Chỉ xác nhận Kafka offset sau khi database commit. Nếu Kafka giao lại sự kiện sau khi giao dịch đã commit, khóa đã tồn tại và số dư không tăng thêm.
3. **Yêu cầu hoàn thành gửi lại.** Với cùng Quest instance đã `COMPLETED`, `quest-service` trả kết quả đã lưu và không tạo sự kiện mới. Việc chuyển trạng thái phải ngăn hai yêu cầu đồng thời tạo hai sự kiện khác ID cho cùng một instance.

Áp dụng cách gửi lại an toàn cho cả thưởng hoàn thành và thưởng Streak. Khóa nghiệp vụ `(user_id, scheduled_date, milestone)` xác định một lần thưởng mốc. Transaction chốt ngày chỉ tạo một sự kiện cho lần thưởng đó; mọi lần gửi lại giữ nguyên `event_id`. Khóa `user_streak` và `last_finalized_date` ngăn job tạo lại thưởng khi chạy trùng. Việc cập nhật số dư phải ngăn mất cập nhật khi hai sự kiện khác nhau cùng cộng thưởng.

## Đã chốt — Lưu trữ và dọn sự kiện

- **Outbox:** mỗi service chạy job dọn hằng ngày, xóa theo từng lô nhỏ các bản ghi có `published_at` cũ hơn 7 ngày. Thời hạn tính từ lúc gửi thành công và có thể cấu hình. Không xóa sự kiện chưa gửi thành công, kể cả khi đã retry nhiều lần.
- **Processed event:** MVP không tự động xóa. Chỉ lưu `consumer_name`, `event_id`, `processed_at`; không lưu payload. `consumer_name` là tên logic ổn định của bên xử lý, không phải ID của instance đang chạy.
- **Khi dữ liệu tăng:** đo dung lượng trước khi thay đổi chính sách. Chỉ đặt hạn xóa chống trùng sau khi đã chốt giới hạn retry/replay, hoặc chuyển khóa chống trùng sang lịch sử trao thưởng bền vững.
- **Giới hạn:** Kafka xác nhận đã lưu sự kiện không đồng nghĩa `user-service` đã cộng thưởng. Khi dựng Kafka cần cấu hình retention phù hợp và theo dõi consumer lag để tránh sự kiện hết hạn trước khi được xử lý. Outbox đã dọn không phải kho replay lịch sử.

## Bước triển khai tiếp theo

Repo đã có khung Maven multi-module, hai service độc lập và các class domain Java thuần cho Quest `ONCE`. Bước tiếp theo là hoàn thiện lát cắt MVP; không cần chốt các tính năng sau MVP trước bước này.

1. Schema MVP cho `quest_template`, `quest_instance` và hai bảng Outbox đã chốt trong [thiết kế database](database-schema.md). Rà các bảng còn lại, gồm `processed_event`, trước migration Liquibase tương ứng (AGENTS.md §5.1).
2. Cụ thể hóa HTTP contract cho tạo Quest ONCE, hoàn thành instance và đọc tiến trình; chốt topic và envelope sự kiện trước khi viết adapter tương ứng.
3. Khi tích hợp auth, xác định cách `quest-service` nhận UUID đã được ánh xạ từ danh tính OIDC và cách lấy múi giờ ban đầu. Không tin `user_id` do client tự khai để phân quyền.
4. Chọn các phiên bản tương thích và cấu hình dev cho PostgreSQL, Kafka, Keycloak khi dựng môi trường. Đặt transaction bao quanh use case qua adapter/decorator hạ tầng để giữ `application` không import Spring.
5. Hoàn thành lát cắt đầu tiên: **tạo Quest một lần → xác nhận hoàn thành → Outbox → Kafka → cộng XP/Gold đúng một lần**. Chứng minh bằng các ca lỗi/retry trong [yêu cầu sản phẩm](../product/requirements.md#6-tình-huống-cần-nghiệm-thu).

Toàn bộ lịch lặp (DAILY/WEEKLY/CUSTOM) và các tính năng xã hội thuộc giai đoạn sau MVP. Chi tiết khởi tạo ngày chốt Streak đầu tiên và theme đăng nhập cần chốt trước khi hiện thực phần tương ứng.

### Prompt để mở lại cuộc thảo luận

> Đọc `docs/architecture/mvp-discussion.md` trong repo Questify và tiếp tục từ mục “Bước triển khai tiếp theo”. Outbox, Idempotent Consumer và chính sách lưu sự kiện đã được duyệt. Kiểm tra workspace hiện tại; trình bày thay đổi cụ thể và xin phép trước khi sửa source code. Duyệt schema trước khi viết migration Liquibase.
