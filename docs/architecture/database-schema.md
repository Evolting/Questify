# Thiết kế Database — Questify MVP

> Trạng thái: Đã chốt schema MVP `ONCE` cho `quest_template`, `quest_instance`, `quest.outbox_event` và `user.outbox_event`; chưa viết migration (Liquibase). Các bảng còn lại vẫn theo bản thiết kế và cần rà trước migration tương ứng. Nguồn luật nghiệp vụ: [requirements.md](../product/requirements.md) (BR-01..BR-24; BR-19 dành cho sau MVP).

## 1. Quyết định nền tảng

| Hạng mục | Lựa chọn |
| --- | --- |
| CSDL | PostgreSQL |
| Bố trí MVP | Hai service độc lập, dùng một database với hai schema: `user` và `quest`. Không FK chéo schema; tham chiếu domain khác chỉ bằng UUID. Có thể tách database sau mà không đổi ranh giới service. `user_streak` ở schema `quest` vì phụ thuộc hoàn thành Quest. |
| Khóa chính | UUID (`gen_random_uuid()` / `uuid_generate_v4()`). |
| Enum | Lưu bằng `varchar` kèm ràng buộc `CHECK`. Không dùng native PG enum (để portable và dễ thêm giá trị). |
| Thời gian | `timestamptz` cho mốc thời gian thật; `date` cho ngày lịch. |
| Migration | Liquibase, changelog định dạng **YAML**. Đặt **theo từng service**: changelog schema `user` ở `services/user-service`, schema `quest` ở `services/quest-service` (mỗi service sở hữu schema của mình). Viết sau khi schema này được chốt (AGENTS.md §5.1). |

## 2. Schema `user` — User & Gamification Service

### `user.app_user`
Hồ sơ người dùng. `user-service` cấp UUID khi tạo tài khoản Questify. UUID này giữ nguyên khi người dùng liên kết hoặc đổi nhà cung cấp đăng nhập.

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| id | uuid | PK | ID cố định của tài khoản Questify |
| email | varchar(255) | NOT NULL, UNIQUE | |
| display_name | varchar(100) | NOT NULL | |
| timezone | varchar(64) | NOT NULL | IANA, ví dụ `Asia/Ho_Chi_Minh` — BR-14 |
| timezone_version | bigint | NOT NULL, default 1 | Tăng mỗi khi múi giờ thay đổi |
| created_at | timestamptz | NOT NULL, default now() | |
| updated_at | timestamptz | NOT NULL, default now() | |

### `user.auth_identity`

Ánh xạ danh tính OIDC đã xác thực tới tài khoản Questify.

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| issuer | text | PK cùng `subject` | Claim `iss` |
| subject | text | PK cùng `issuer` | Claim `sub` |
| user_id | uuid | NOT NULL, FK → app_user(id) | Một tài khoản có thể có nhiều danh tính đăng nhập |

Khi đổi nhà cung cấp, liên kết cặp `issuer` và `subject` mới với UUID hiện có sau khi xác minh quyền sở hữu tài khoản. Email không đủ để tự động liên kết.

### `user.user_progress`
XP, Level, số dư Gold của người dùng.

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| user_id | uuid | PK, FK → app_user(id) | |
| level | int | NOT NULL, default 1, CHECK (level >= 1) | BR-02 |
| current_xp | bigint | NOT NULL, default 0, CHECK (current_xp >= 0) | XP trong level hiện tại — BR-03; MVP không undo nên không âm |
| gold_balance | bigint | NOT NULL, default 0, CHECK (gold_balance >= 0) | BR-06/07; MVP không undo nên không âm |
| updated_at | timestamptz | NOT NULL, default now() | |

### `user.reward`
Phần thưởng do người dùng tự định nghĩa.

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| id | uuid | PK | |
| user_id | uuid | NOT NULL, FK → app_user(id) | |
| name | varchar(150) | NOT NULL | |
| cost_gold | bigint | NOT NULL, CHECK (cost_gold > 0) | BR-06 |
| is_active | boolean | NOT NULL, default true | Ẩn/xóa mềm |
| created_at | timestamptz | NOT NULL, default now() | |
| updated_at | timestamptz | NOT NULL, default now() | |

Index: `(user_id, is_active)`.

### `user.reward_redemption`
Lịch sử đổi thưởng — bất biến (BR-08, BR-09). Không UPDATE, không DELETE (chặn ở tầng ứng dụng).

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| id | uuid | PK | |
| user_id | uuid | NOT NULL, FK → app_user(id) | |
| reward_id | uuid | NOT NULL, FK → reward(id) | |
| reward_name_snapshot | varchar(150) | NOT NULL | Chụp tên lúc đổi (reward có thể đổi tên sau) |
| cost_gold_snapshot | bigint | NOT NULL | Chụp giá lúc đổi |
| redeemed_at | timestamptz | NOT NULL, default now() | |

Index: `(user_id, redeemed_at desc)`.

## 3. Schema `quest` — Quest Engine Service

Các cột `user_id` ở schema này là **tham chiếu** tới `user.app_user(id)`, không đặt FK chéo schema (để tách DB sau).

### `quest.user_settings`

Bản sao múi giờ theo UUID nội bộ. `user-service` là nguồn dữ liệu chính.

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| user_id | uuid | PK | Tham chiếu app_user |
| timezone | varchar(64) | NOT NULL | Múi giờ IANA dùng để tính `today_local` |
| timezone_version | bigint | NOT NULL | Phiên bản gần nhất nhận từ `user-service` |

`quest-service` cập nhật bản sao khi nhận phiên bản mới hơn để sự kiện trùng hoặc đến muộn không ghi đè múi giờ mới. Khi chưa có bản sao, thao tác phụ thuộc ngày cần chờ đồng bộ và thử lại. Job xét quá hạn bỏ qua người dùng đó trong lượt hiện tại.

### `quest.category`
Danh mục do người dùng tự tạo (BR-05 — chỉ phân loại, không ảnh hưởng thưởng).

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| id | uuid | PK | |
| user_id | uuid | NOT NULL | Tham chiếu app_user |
| name | varchar(100) | NOT NULL | |
| created_at | timestamptz | NOT NULL, default now() | |

Ràng buộc: UNIQUE `(user_id, name)`.

### `quest.quest_template`
Khuôn Quest một lần (`ONCE`, BR-18). Mỗi template có một ngày thực hiện và tối đa một instance.

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| id | uuid | PK | |
| user_id | uuid | NOT NULL | Tham chiếu app_user |
| title | varchar(200) | NOT NULL, CHECK (length(btrim(title)) > 0) | Không cho tên rỗng hoặc chỉ có khoảng trắng |
| difficulty | varchar(10) | NOT NULL, CHECK IN ('EASY','MEDIUM','HARD') | BR-04 |
| category_id | uuid | NULL, FK → category(id) | BR-05 |
| recurrence_type | varchar(10) | NOT NULL, default 'ONCE', CHECK (recurrence_type = 'ONCE') | MVP chỉ hỗ trợ Quest một lần |
| start_date | date | NOT NULL | |
| is_active | boolean | NOT NULL, default true | Sửa/xóa mềm — BR-23 |
| created_at | timestamptz | NOT NULL, default now() | |
| updated_at | timestamptz | NOT NULL, default now() | |

Ràng buộc MVP: domain tự đặt `recurrenceRule = ONCE`, adapter lưu `recurrence_type = ONCE`, API không nhận quy tắc lặp. `recurrence_config` và `end_date` không thuộc schema MVP; khi hỗ trợ lịch lặp sau MVP sẽ thêm chúng, mở rộng CHECK và áp dụng BR-19 bằng migration mới.

Index: `(user_id, is_active)`.

### `quest.quest_instance`
Lần xuất hiện theo ngày — đơn vị người dùng hoàn thành (BR-18).

| Cột                  | Kiểu        | Ràng buộc                                                              | Ghi chú                                          |
| -------------------- | ----------- | ---------------------------------------------------------------------- | ------------------------------------------------ |
| id                   | uuid        | PK                                                                     |                                                  |
| template\_id         | uuid        | NOT NULL, FK → quest\_template(id)                                     |                                                  |
| user\_id             | uuid        | NOT NULL                                                               | Denormalize để query theo user + ngày            |
| scheduled\_date      | date        | NOT NULL                                                               | Ngày instance thuộc về — BR-13                   |
| status               | varchar(10) | NOT NULL, default 'PENDING', CHECK IN ('PENDING','COMPLETED','FAILED') | FAILED = tự đóng khi quá hạn — BR-22             |
| difficulty\_snapshot | varchar(10) | NOT NULL, CHECK IN ('EASY','MEDIUM','HARD')                            | Chụp lúc sinh; instance đã xong bất biến — BR-23 |
| xp\_awarded          | int         | NULL                                                                   | Ghi lúc hoàn thành — BR-04                       |
| gold\_awarded        | int         | NULL                                                                   | Ghi lúc hoàn thành — BR-04                       |
| completed\_at        | timestamptz | NULL                                                                   | Chỉ lưu vết — BR-13                              |
| created\_at          | timestamptz | NOT NULL, default now()                                                |                                                  |
| updated\_at          | timestamptz | NOT NULL, default now()                                                |                                                  |

Ràng buộc: UNIQUE `(template_id)` — mỗi template có tối đa một instance trong MVP (BR-18). CHECK trạng thái/thưởng: `COMPLETED` yêu cầu `xp_awarded`, `gold_awarded`, `completed_at` đều NOT NULL; `PENDING` hoặc `FAILED` yêu cầu cả ba trường đều NULL. Khi tạo Quest, `quest_instance.user_id` và `scheduled_date` phải khớp `quest_template.user_id` và `start_date`; template và instance được lưu trong cùng transaction. Khi hỗ trợ lịch lặp, migration sẽ thay UNIQUE `(template_id)` bằng UNIQUE `(template_id, scheduled_date)`.

Index:
- `(user_id, scheduled_date)` — lấy toàn bộ instance được lên lịch trong ngày D (BR-10).
- `(status, scheduled_date)` — quét instance quá hạn để auto-fail (BR-22).

### `quest.user_streak`
Trạng thái chuỗi hiện tại (BR-11, BR-12).

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| user_id | uuid | PK | Tham chiếu app_user |
| current_streak | int | NOT NULL, default 0, CHECK (current_streak >= 0) | BR-11 |
| last_valid_date | date | NULL | Ngày hợp lệ gần nhất |
| last_finalized_date | date | NULL | Ngày đã chốt gần nhất, kể cả ngày không hợp lệ. Dùng để tiếp tục sau khi job gián đoạn và tránh chốt lại ngày cũ. |
| updated_at | timestamptz | NOT NULL, default now() | |

## 4. Luồng sự kiện (Kafka)

| Sự kiện | Phát bởi | Tiêu thụ bởi | Tác động |
| --- | --- | --- | --- |
| `QuestCompletedEvent(user_id, difficulty, xp, gold)` | quest-service (khi instance → COMPLETED) | user-service | Cộng XP/Gold `user_progress`, xử lý lên cấp (BR-03, BR-04) |
| `StreakMilestoneReachedEvent(user_id, scheduled_date, milestone, bonus_xp, bonus_gold)` | quest-service (khi chốt ngày đạt mốc) | user-service | Cộng thưởng một lần theo khóa `(user_id, scheduled_date, milestone)` (BR-12) |
| `UserTimezoneChangedEvent(user_id, timezone, timezone_version)` | user-service (khi tạo hồ sơ hoặc cập nhật múi giờ) | quest-service | Tạo hoặc cập nhật `quest.user_settings`; khởi tạo `quest.user_streak` nếu chưa có (BR-14, BR-15) |

Job nền của `quest-service` tính Streak sau khi ngày địa phương kết thúc (BR-11, BR-22).

### 4.1 Transactional Outbox — `quest.outbox_event` và `user.outbox_event`

Mỗi service sở hữu một bảng Outbox độc lập trong schema của mình. `quest-service` ghi sự kiện hoàn thành và thưởng Streak; `user-service` ghi sự kiện tạo/cập nhật múi giờ. Cả hai bảng dùng cấu trúc MVP đã chốt dưới đây.

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| event_id | uuid | PK | Cấp một lần khi tạo sự kiện; giữ nguyên khi retry/replay |
| event_type | varchar(100) | NOT NULL | Tên loại sự kiện trong bảng trên |
| payload | jsonb | NOT NULL | Dữ liệu sự kiện; `user_id` là UUID nội bộ |
| occurred_at | timestamptz | NOT NULL | Thời điểm xảy ra sự kiện; giữ nguyên khi gửi lại |
| published_at | timestamptz | NULL | Chỉ ghi sau khi Kafka xác nhận gửi thành công |

Index MVP:
- `(occurred_at, event_id)` WHERE `published_at IS NULL` — đọc các sự kiện chưa gửi.
- `(published_at)` WHERE `published_at IS NOT NULL` — dọn các sự kiện đã gửi quá hạn lưu.

Quy tắc transaction và gửi lại:
- Ghi thay đổi nghiệp vụ và Outbox trong cùng transaction local. Lỗi một phần thì rollback cả hai. Request hoàn thành không trực tiếp gửi Kafka.
- Job của service gửi các bản ghi chưa có `published_at` lên Kafka. Envelope gồm `event_id`, `event_type`, `occurred_at` và `payload`; topic/key cụ thể được chốt trước khi viết adapter. Các trường trong bảng sự kiện là nội dung payload.
- Kafka đã nhận nhưng job dừng trước khi lưu `published_at` thì lần chạy sau có thể gửi trùng. Không tạo `event_id` mới cho lần gửi lại.
- Hai yêu cầu hoàn thành đồng thời chỉ được chuyển một instance từ `PENDING` sang `COMPLETED` một lần. Yêu cầu lặp trả kết quả đã lưu, không ghi thêm sự kiện, kể cả khi bản ghi Outbox cũ đã được dọn.
- Với thưởng Streak, một khóa nghiệp vụ `(user_id, scheduled_date, milestone)` chỉ tạo một sự kiện. Khóa `user_streak` và kiểm tra `last_finalized_date` nằm cùng transaction ghi sự kiện.

**Chính sách đã duyệt:** job dọn hằng ngày, xóa theo từng lô nhỏ bản ghi có `published_at` cũ hơn 7 ngày. Thời hạn cấu hình được và tính từ `published_at`, không phải `occurred_at`. Không xóa bản ghi chưa gửi thành công. Bảng Outbox không phải kho lưu trữ lịch sử lâu dài.

### 4.2 Idempotent Consumer — `user.processed_event`

Lưu dấu vết các sự kiện thưởng đã xử lý; không lưu payload. Cấu trúc hạ tầng đề xuất để duyệt trước migration:

| Cột | Kiểu | Ràng buộc | Ghi chú |
| --- | --- | --- | --- |
| consumer_name | varchar(100) | PK cùng `event_id` | Tên logic ổn định của handler, không phải ID instance |
| event_id | uuid | PK cùng `consumer_name` | ID từ envelope của sự kiện |
| processed_at | timestamptz | NOT NULL, default now() | Thời điểm xử lý thành công |

- Trong cùng transaction, insert khóa chống trùng rồi cập nhật `user_progress`. Chỉ giao dịch insert thành công mới cộng thưởng; khóa trùng được bỏ qua. Nếu cập nhật số dư thất bại, insert cũng rollback để Kafka có thể giao lại.
- Đồng bộ cập nhật `user_progress` để hai sự kiện khác ID cùng đến không làm mất XP/Gold của nhau. Chỉ xác nhận Kafka offset sau khi database commit.
- **Chính sách đã duyệt:** MVP không tự động xóa các bản ghi này. Việc giới hạn thời gian lưu cần một quyết định riêng về giới hạn retry/replay hoặc chuyển khóa chống trùng sang lịch sử trao thưởng bền vững.
- `quest-service` xử lý sự kiện múi giờ bằng so sánh `timezone_version`; sự kiện trùng/cũ không cập nhật lại múi giờ hoặc reset Streak. Không cần thêm bảng processed event cho luồng này trong MVP.

## 5. Job nền

- Job dùng múi giờ trong `quest.user_settings` để tính `today_local`. Xử lý từng ngày đã kết thúc theo thứ tự, gồm cả ngày không có instance. Nếu job gián đoạn, xử lý bù các ngày còn thiếu sau `last_finalized_date`. Ngày đã chốt vẫn giữ nguyên khi đổi múi giờ.
- Với mỗi người dùng và ngày cần chốt, khóa bản ghi `user_streak` và kiểm tra lại `last_finalized_date` trong transaction. Chuyển instance còn `PENDING` của ngày đó sang `FAILED`, xét toàn bộ instance theo BR-10, rồi cập nhật Streak và `last_finalized_date`.
- Nếu đạt mốc, ghi `StreakMilestoneReachedEvent` vào `quest.outbox_event` trong cùng transaction cập nhật Streak. Job gửi lại giữ nguyên `event_id`; `user-service` dùng `user.processed_event` để không cộng lại thưởng.
- Job gửi Outbox và job dọn Outbox thuộc từng service; job chốt Streak chỉ thuộc `quest-service`. Dọn Outbox không xóa dấu vết trong `user.processed_event`.

## 6. Ánh xạ luật nghiệp vụ → schema

| BR | Thể hiện ở |
| --- | --- |
| BR-01/02/03 | `user_progress.level`, `current_xp` (logic ở service) |
| BR-04/05 | `quest_instance.xp_awarded`, `gold_awarded`, `difficulty_snapshot`; `category` |
| BR-06/07/08/09 | `reward`, `reward_redemption` |
| BR-10/11/12 | `quest_instance.scheduled_date` + `status`; `user_streak` |
| BR-13/14/15 | `quest_instance.scheduled_date`, `completed_at`, `app_user.timezone` và bản sao `quest.user_settings`. Cập nhật múi giờ không sửa ngày đã lên lịch hoặc lịch sử chuỗi. |
| BR-16/17 | Không có cột undo; `reward_redemption` và instance COMPLETED bất biến |
| BR-18, BR-20..24 | `quest_template`, `quest_instance`, `category`; BR-19 dành cho sau MVP |

## 7. Quyết định và giả định

1. **Đã chốt cho MVP:** mọi `quest_instance` bắt buộc thuộc một `quest_template` (`template_id` NOT NULL, UNIQUE). Mỗi Quest `ONCE` tạo đúng một template và một instance trong cùng transaction. Template giữ phần định nghĩa; instance giữ trạng thái theo ngày.
2. **Đã chốt cho MVP:** `recurrence_type` chỉ nhận `ONCE` và có default `ONCE`; chưa có `recurrence_config` hoặc `end_date`. Lịch DAILY/WEEKLY/CUSTOM và BR-19 cần migration riêng sau MVP.
3. **Đã chốt cho MVP:** `quest.outbox_event` và `user.outbox_event` có cùng cấu trúc, mỗi service chỉ ghi bảng của mình. Sự kiện và thay đổi nghiệp vụ được lưu cùng transaction; `event_id` giữ nguyên khi gửi lại.
4. **Đã chốt:** `user_streak` và `category` đặt ở schema `quest`.
5. **Đã chốt:** không đồng bộ hóa cột audit giữa các bảng. Mỗi bảng khai báo `created_at` / `updated_at` theo đúng nhu cầu của nó (ví dụ `user_progress` và `user_streak` chỉ có `updated_at`; `reward_redemption` chỉ có `redeemed_at` vì bất biến — BR-09). Phía JPA có thể dùng `@MappedSuperclass` + JPA Auditing cho nhóm bảng có đủ cả hai cột, nhưng đó là chi tiết của `adapters/out/persistence`, không áp đặt lên schema hay domain.
