# Questify — Thảo luận MVP còn dang dở

Ghi chú bàn giao ngày 30/11/2026. Đọc mục **Câu hỏi để tiếp tục** trước nếu đang mở tài liệu trên máy khác.

## Đã chốt

- MVP gồm Quest, XP, Gold và đổi thưởng. MVP bắt đầu với hai service Spring Boot độc lập: `quest-service` và `user-service`.
- Hoàn thành Quest cần xác nhận vì thao tác không thể hoàn tác.
- `user-service` cấp UUID cố định cho tài khoản Questify. Danh tính OIDC (`iss` + `sub`) được liên kết với UUID này. Khi đổi nhà cung cấp đăng nhập, liên kết danh tính mới với tài khoản hiện có sau khi xác minh quyền sở hữu.
- `user-service` quản lý múi giờ. `quest-service` tra bản sao múi giờ theo UUID để tính ngày địa phương và xử lý Quest quá hạn. Phiên bản múi giờ bảo vệ bản sao khỏi các sự kiện đến sai thứ tự.
- Job của `quest-service` chốt Streak sau khi ngày địa phương kết thúc. Ngày hợp lệ có ít nhất một Quest instance và tất cả đều `COMPLETED`, bất kể lịch lặp. Ngày trống hoặc có Quest chưa hoàn thành đặt chuỗi về 0. Job xử lý các ngày theo thứ tự và chỉ tính mỗi ngày một lần. Mốc 3 thưởng 50 XP và 20 Gold. Mốc 7 thưởng 200 XP và 100 Gold rồi bắt đầu chu kỳ mới.

UUID, múi giờ và luật Streak đã được ghi vào [thiết kế database](database-schema.md) và [yêu cầu sản phẩm](../product/requirements.md). [README](../../README.md) vẫn mô tả MVP dạng modular monolith. [AGENTS.md](../../AGENTS.md) vẫn ghi giới hạn một lần chạm hoặc nhấp. Hai đoạn này cần đồng bộ với quyết định về service và bước xác nhận.

## Đang thảo luận — Cộng XP và Gold đúng một lần

**Đề xuất chưa duyệt:** Transactional Outbox + Idempotent Consumer.

Ví dụ, hoàn thành một Quest mức Trung bình được 30 XP và 5 Gold:

1. **Transactional Outbox.** Trong cùng một giao dịch database, `quest-service` đánh dấu Quest `COMPLETED` và ghi sự kiện thưởng vào `outbox_event`. Một tiến trình nền gửi sự kiện lên Kafka. Nếu Quest đã được lưu mà Kafka tạm gián đoạn, sự kiện còn trong bảng để gửi lại với cùng `eventId`.
2. **Idempotent Consumer.** `user-service` ghi nhận `eventId` trong `processed_event` cùng giao dịch cộng XP và Gold. Nếu Kafka giao lại sự kiện sau khi giao dịch đã commit, ID đã tồn tại và số dư không tăng thêm.
3. **Yêu cầu hoàn thành gửi lại.** Với cùng Quest instance đã `COMPLETED`, `quest-service` trả kết quả đã lưu và không tạo sự kiện mới. Việc chuyển trạng thái phải ngăn hai yêu cầu đồng thời tạo hai sự kiện khác ID cho cùng một instance.

Đề xuất áp dụng cách gửi lại an toàn cho cả thưởng hoàn thành và thưởng Streak. Thiết kế Streak đã dự kiến khóa nghiệp vụ `(user_id, scheduled_date, milestone)` cho mỗi mốc.

## Câu hỏi để tiếp tục

**Có chấp nhận việc Quest báo đã hoàn thành ngay sau khi lưu, còn số dư XP và Gold cập nhật sau khi `user-service` xử lý sự kiện, với mỗi khoản thưởng chỉ được cộng một lần không?**

Nếu chốt phương án này, cập nhật [thiết kế database](database-schema.md) với bảng outbox, bảng sự kiện đã xử lý và các tình huống nghiệm thu khi gửi lại. Duyệt schema trước khi viết migration Liquibase. Lát cắt đầu tiên là **tạo Quest một lần → xác nhận hoàn thành → cộng XP/Gold đúng một lần**.

### Prompt để mở lại cuộc thảo luận

> Đọc `docs/architecture/mvp-discussion.md` trong repo Questify và tiếp tục từ mục “Câu hỏi để tiếp tục”. Giải thích bằng ví dụ Quest 30 XP và 5 Gold nếu cần. Chờ tôi chốt trước khi coi cơ chế trao thưởng là quyết định đã duyệt.
