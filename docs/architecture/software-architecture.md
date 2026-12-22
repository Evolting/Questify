# Kiến trúc phần mềm — Questify

> Trạng thái: Bản chốt cho Giai đoạn 1 (hai service độc lập). Liên quan: [requirements.md](../product/requirements.md), [database-schema.md](./database-schema.md), [mvp-discussion.md](./mvp-discussion.md).

## 1. Tổng quan

Questify là ứng dụng theo dõi thói quen game hóa, xây dựng theo kiến trúc hướng domain. MVP bắt đầu ngay với **hai service Spring Boot độc lập** (`quest-service`, `user-service`), mỗi service sở hữu một schema riêng. Frontend là React (web) và React Native (mobile); giao tiếp bất đồng bộ giữa hai service qua Kafka.

Lộ trình (theo README):
1. Giai đoạn 1 — Hai service độc lập `quest-service` và `user-service` trong một repo Maven multi-module, DB Postgres hai schema.
2. Giai đoạn 2 — API Gateway + Docker Compose.
3. Giai đoạn 3 — Mở rộng event-driven; Outbox + Kafka cho trao thưởng và đồng bộ múi giờ đã có trong MVP.
4. Giai đoạn 4 — Kubernetes + observability + CI/CD.

## 2. Tech stack

| Tầng | Công nghệ | Phiên bản | Ghi chú |
| --- | --- | --- | --- |
| Ngôn ngữ backend | Java | 21 (LTS) | record, pattern matching, virtual threads |
| Framework | Spring Boot | 3.4.x | |
| Build | Maven (multi-module) | 3.9.x | parent POM + module theo service |
| API Gateway | Spring Cloud Gateway | Spring Cloud 2024.x | định tuyến + xác thực tập trung (từ Giai đoạn 2) |
| Xác thực | Keycloak (OAuth2 / OIDC) | 26.x | self-registration; phát JWT |
| Bảo mật service | Spring Security (resource server, JWT) | theo Spring Boot | verify JWT Keycloak |
| CSDL | PostgreSQL | 16+ | một DB, hai schema (MVP) |
| Migration | Liquibase (YAML) | theo Spring Boot | changelog theo từng service |
| ORM | Spring Data JPA / Hibernate | theo Spring Boot | |
| Mapping DTO | MapStruct | 1.6.x | bắt buộc dùng DTO (AGENTS.md §4.A.1) |
| Messaging | Apache Kafka | — | event inter-domain (`QuestCompletedEvent`...) |
| Cache / leaderboard | Redis | — | giai đoạn Social (sau MVP) |
| Frontend web | React + TypeScript | — | Zustand/Redux Toolkit + TanStack Query |
| Frontend mobile | React Native + TypeScript | — | |
| Container | Docker + Docker Compose | — | |
| Orchestration | Kubernetes (Minikube/k3s) | — | Giai đoạn 4 |
| Observability | Prometheus + Grafana; ELK/Loki | — | |
| CI/CD | GitHub Actions + Trivy | — | |

## 3. Cấu trúc code

### 3.1 Module (Maven multi-module)

```
questify-parent (pom)
├── common               (thư viện dùng chung: DTO sự kiện, tiện ích, cấu hình bảo mật chung)
├── user-service         (domain User & Gamification)
└── quest-service        (domain Quest Engine)
```

- MVP chạy `quest-service` và `user-service` thành hai Spring Boot app độc lập, mỗi service chỉ truy cập schema của mình.
- `common` chứa các record sự kiện Kafka và mã dùng chung, **không** chứa entity của domain khác.

### 3.2 Kiến trúc trong mỗi service — Hexagonal (Ports & Adapters)

Cả hai service dùng Hexagonal. Cấu trúc package:

```
<service>/src/main/java/com/questify/<domain>/
├── domain/              aggregate, value object, domain service, domain event
│                        → Java thuần, KHÔNG import Spring / JPA / Kafka
├── application/
│   ├── <X>UseCase.java        port in (ca sử dụng)
│   └── port/out/              port out (interface do nghiệp vụ định nghĩa)
│       ├── <X>Repository.java
│       ├── EventPublisher.java
│       └── TimeProvider.java
└── adapters/
    ├── in/web/                REST controller → gọi use case
    ├── out/persistence/       JPA entity + adapter + mapper (MapStruct)
    ├── out/messaging/         Kafka publisher / consumer
    └── out/time/              cung cấp today_local theo múi giờ người dùng
```

Quy tắc bắt buộc:
- **Chiều phụ thuộc hướng vào trong:** `adapters → application → domain`. `domain` và `application` không import framework.
- **Port thuộc về tầng nghiệp vụ:** interface `port/out` nằm trong `application`, không nằm cạnh code hạ tầng. Adapter `implements` các interface này.
- **Transaction bao quanh use case:** adapter/decorator Spring quản lý transaction local cho nghiệp vụ và Outbox, hoặc cho cộng thưởng và khóa chống trùng. `application` vẫn không import Spring.
- **Hai biểu diễn mỗi aggregate:** domain object (thuần) ở `domain/`, JPA entity ở `adapters/out/persistence/`. Mapping bằng MapStruct. Tuyệt đối **không** dùng JPA entity làm domain object.
- **Không trả JPA entity hay domain object ra controller:** dùng DTO (AGENTS.md §4.A.1).

Các quy tắc này được phản ánh trong AGENTS.md §4.A để mọi agent áp dụng thống nhất.

### 3.3 Mô hình domain — DDD (tactical)

Các luật nghiệp vụ áp dụng cho MVP nằm trong tầng `domain/` của hai service, không nằm ở controller hay adapter. BR-19 về lịch lặp được hoãn đến giai đoạn sau MVP.

**quest-service**

| Aggregate Root | Value Object bên trong | Luật canh giữ |
| --- | --- | --- |
| `QuestTemplate` | `Difficulty`, `RecurrenceRule`, `DateRange` | BR-18 (MVP chỉ `ONCE`, một ngày thực hiện và một instance); BR-19 dành cho giai đoạn hỗ trợ lặp lại |
| `QuestInstance` | `Difficulty`, `InstanceStatus` | BR-21 (chỉ hoàn thành instance của hôm nay), BR-04 (gán XP/Gold) |
| `UserStreak` | — | BR-11, BR-12 (tăng, đứt, mốc thưởng); `last_finalized_date` ghi ngày đã chốt gần nhất để xử lý bù và tránh tính lại |
| `Category` | — | — |

Domain service: `StreakPolicy` (BR-10/11/12). `InstanceGenerator` cho lịch lặp lại (BR-19) thuộc giai đoạn sau MVP.
Domain event: `QuestCompleted`, `StreakMilestoneReached`.

**user-service**

| Aggregate Root | Value Object bên trong | Luật canh giữ |
| --- | --- | --- |
| `UserProfile` | — | JIT provisioning từ token Keycloak |
| `UserProgress` | `Level`, `Xp`, `Gold` | BR-01, BR-02, BR-03 (công thức, lên cấp, XP dư) |
| `Reward` | `Gold` | BR-06 (giá > 0) |
| `RewardRedemption` | `Gold` | BR-08, BR-09 (xác nhận, bất biến) |

Domain service: `LevelingPolicy` (BR-03), `RedemptionPolicy` (BR-07/08).

Quy ước: Value Object không có bảng riêng — map thành cột trên bảng của Entity sở hữu (`@Embeddable` hoặc converter). Hai aggregate khác nhau tham chiếu nhau bằng **id**, không ôm object (ví dụ `QuestInstance` giữ `templateId`).

## 4. Ranh giới service và sở hữu dữ liệu

| Service | Sở hữu (schema) | Trách nhiệm |
| --- | --- | --- |
| user-service | `user` | Hồ sơ người dùng, XP/Level, Gold, phần thưởng, lịch sử đổi thưởng |
| quest-service | `quest` | Quest template/instance, danh mục, streak, sinh instance, auto-fail và chốt ngày |

Nguyên tắc:
- Mỗi service chỉ truy cập schema của mình. Tham chiếu domain khác bằng UUID, không FK chéo (xem [database-schema.md](./database-schema.md)).
- Không gọi DB của service khác trực tiếp; trao đổi qua REST (đồng bộ) hoặc Kafka (bất đồng bộ).

**Sinh instance (quest-service):** trong MVP, khi tạo template `ONCE`, tạo đúng một instance cho ngày thực hiện **đồng bộ, trong cùng transaction**. Nếu lưu template hoặc instance thất bại thì rollback cả hai. API tạo Quest không nhận quy tắc lặp; việc sinh nhiều instance theo lịch thuộc giai đoạn sau.

## 5. Giao tiếp

### 5.1 Đồng bộ — REST qua API Gateway
- Client → Spring Cloud Gateway → service tương ứng.
- Gateway xác thực JWT tập trung, định tuyến theo path (`/api/users/**` → user-service, `/api/quests/**` → quest-service).
- Dùng cho thao tác do người dùng kích hoạt cần phản hồi ngay (tạo Quest, hoàn thành, đổi thưởng, xem hồ sơ).

### 5.2 Bất đồng bộ — Kafka events
Dùng cho giao tiếp giữa domain độc lập, tránh phụ thuộc trực tiếp (AGENTS.md §4.A.2).

| Sự kiện | Phát bởi | Tiêu thụ bởi | Tác động |
| --- | --- | --- | --- |
| `QuestCompletedEvent(user_id, difficulty, xp, gold)` | quest-service | user-service | Cộng XP/Gold, xử lý lên cấp (BR-03, BR-04) |
| `StreakMilestoneReachedEvent(user_id, scheduled_date, milestone, bonus_xp, bonus_gold)` | quest-service | user-service | Cộng thưởng một lần theo khóa `(user_id, scheduled_date, milestone)` (BR-12) |
| `UserTimezoneChangedEvent(user_id, timezone, timezone_version)` | user-service (khi tạo hồ sơ hoặc cập nhật múi giờ) | quest-service | Tạo hoặc cập nhật `quest.user_settings`; khởi tạo `quest.user_streak` nếu chưa có (BR-14, BR-15) |

- Hoàn thành Quest (quest-service) và trao thưởng (user-service) tách qua event → hai domain không phụ thuộc đồng bộ.
- `user_id` trong mọi sự kiện là UUID nội bộ của Questify (`user.app_user.id`), độc lập với danh tính OIDC.
- **Transactional Outbox đã duyệt:** mỗi service ghi thay đổi nghiệp vụ và sự kiện vào bảng `outbox_event` của mình trong cùng transaction. Job thuộc service gửi các sự kiện chưa gửi lên Kafka, chỉ đặt `published_at` khi Kafka xác nhận. Request hoàn thành không trực tiếp gửi Kafka.
- **Envelope:** `event_id`, `event_type`, `occurred_at`, `payload`. Các tham số trong bảng trên thuộc payload. Mỗi sự kiện giữ nguyên `event_id` khi retry/replay. Topic và Kafka key cụ thể chốt trước khi viết adapter.
- **Idempotent Consumer đã duyệt:** `user-service` insert `(consumer_name, event_id)` vào `user.processed_event` trong cùng transaction cộng XP/Gold. Khóa chính ngăn xử lý trùng; chỉ xác nhận Kafka offset sau commit. Cập nhật số dư cần ngăn mất cập nhật khi hai sự kiện khác nhau cùng đến.
- **Phản hồi:** Quest báo hoàn thành sau khi transaction lưu Quest và Outbox commit. XP/Gold hiển thị số dư đã được `user-service` xử lý; số dư có thể cập nhật sau, không có thời gian chờ cố định. Request hoàn thành lặp trả kết quả đã lưu và không tạo sự kiện mới.
- `quest-service` chỉ áp dụng múi giờ có `timezone_version` mới hơn bản sao hiện tại; sự kiện trùng hoặc đến muộn không ghi đè múi giờ mới và không đặt lại Streak đã có. Khi chưa có bản sao, thao tác phụ thuộc ngày chờ đồng bộ và thử lại; job bỏ qua người dùng đó trong lượt hiện tại.
- (Sau MVP) Notification Service tiêu thụ các event để gửi thông báo.

## 6. Xác thực và phân quyền

- **Keycloak** là Identity Provider: giữ credential, phát JWT (OIDC), hỗ trợ **self-registration**, quên mật khẩu, xác minh email, (tùy chọn) social login.
- Backend là **OAuth2 Resource Server**: verify chữ ký JWT bằng public key Keycloak; không tự quản password.
- **Định danh nghiệp vụ:** `user-service` cấp `user.app_user.id` là UUID riêng của tài khoản Questify, không lấy từ Keycloak `sub`. Mọi dữ liệu nghiệp vụ và sự kiện dùng UUID này.
- **JIT provisioning:** `user-service` tra cặp claim đã xác thực `iss` + `sub` trong `user.auth_identity` (`issuer`, `subject`) để lấy `user_id`. Nếu chưa được liên kết, tạo `app_user` với UUID mới từ thông tin hồ sơ trong token, bản ghi `auth_identity` và `user_progress` (Level 1, XP/Gold bằng 0), đồng thời ghi `UserTimezoneChangedEvent` vào `user.outbox_event` trong cùng transaction. Job gửi sự kiện với múi giờ ban đầu và `timezone_version` lên Kafka sau commit.
- **Sở hữu dữ liệu:** khi nhận sự kiện múi giờ, `quest-service` tự tạo `quest.user_settings` và khởi tạo `quest.user_streak` bằng 0 nếu chưa có. `user-service` chỉ ghi schema `user`.
- **Liên kết nhà cung cấp:** sau khi xác minh quyền sở hữu tài khoản, liên kết cặp `issuer` + `subject` mới với UUID hiện có. UUID nghiệp vụ giữ nguyên khi đổi nhà cung cấp; không tự động liên kết chỉ dựa vào email.

## 7. Job nền

- **Lịch chạy:** `quest-service` chạy job định kỳ (ví dụ mỗi giờ), dùng bản sao múi giờ trong `quest.user_settings` để tính `today_local` cho từng người dùng.
- **Thứ tự bắt buộc (BR-11, BR-22):** xử lý từng ngày `D < today_local` theo thứ tự, gồm cả ngày không có instance. Trong cùng transaction, khóa `user_streak`, kiểm tra lại `last_finalized_date`, chuyển các instance ngày D còn `PENDING` sang `FAILED` trước, rồi mới chốt Streak.
- **Chốt Streak (BR-10..12):** ngày có ít nhất một instance và tất cả đều `COMPLETED` thì tăng chuỗi; ngày trống hoặc còn instance chưa hoàn thành thì đặt chuỗi về 0. Mốc 3 ghi nhận +50 XP / +20 Gold; mốc 7 ghi nhận +200 XP / +100 Gold rồi đặt chuỗi về 0.
- **Chống tính lại và xử lý bù:** cập nhật `last_finalized_date` cùng transaction với Streak; job tiếp tục các ngày còn thiếu sau ngày này khi chạy lại. Ngày đã chốt giữ nguyên khi đổi múi giờ.
- **Thưởng mốc:** ghi `StreakMilestoneReachedEvent` vào `quest.outbox_event` cùng transaction chốt ngày. Khóa nghiệp vụ `(user_id, scheduled_date, milestone)` chỉ tạo một lần thưởng; gửi lại dùng cùng `event_id`, `user-service` chống trùng qua `user.processed_event`.
- **Gửi Outbox:** từng service chạy job đọc sự kiện chưa gửi và gọi Kafka. Gửi lỗi hoặc chưa lưu được xác nhận thì retry cùng ID; không xóa sự kiện chưa gửi thành công.
- **Dọn Outbox:** từng service chạy hằng ngày, xóa theo từng lô nhỏ bản ghi có `published_at` cũ hơn 7 ngày. Thời hạn cấu hình được. MVP không tự động xóa `processed_event`; bảng chỉ giữ `consumer_name`, `event_id`, `processed_at`, không giữ payload.

## 8. Observability & vận hành

- **Metrics:** Spring Boot Actuator + Micrometer → Prometheus; dashboard Grafana.
- **Log tập trung:** ELK Stack hoặc Loki.
- **Container:** Docker cho mọi service + frontend; Docker Compose cho môi trường dev (Postgres, Kafka, Keycloak, Redis).
- **Orchestration:** Kubernetes (Minikube/k3s) + HPA (Giai đoạn 4).
- **CI/CD:** GitHub Actions — test, build image, quét lỗ hổng Trivy, deploy.
- **Secret:** không commit; qua `.env` / Config Server / K8s Secret (AGENTS.md §5.3).
- **Vận hành sự kiện:** theo dõi Outbox chưa gửi, lỗi gửi và Kafka consumer lag. Kafka xác nhận gửi không đồng nghĩa consumer đã cộng thưởng; retention của Kafka phải đủ cho thời gian gián đoạn được hỗ trợ. Outbox đã dọn không dùng để replay lịch sử.

## 9. Các quyết định kiến trúc (ADR tóm tắt)

| # | Quyết định | Lý do |
| --- | --- | --- |
| ADR-01 | Hai service Spring Boot độc lập ngay từ MVP | Giữ ranh giới `user` và `quest` ngay từ đầu, phù hợp mục tiêu học Microservices và DevOps |
| ADR-02 | Maven multi-module | Quản lý hai service độc lập trong cùng repo và dùng chung cấu hình build |
| ADR-03 | Java 21 + Spring Boot 3.4 | LTS mới nhất; đáp ứng AGENTS.md Java 17+ |
| ADR-04 | Một DB, hai schema; không FK chéo | Ranh giới dữ liệu rõ; tách DB sau dễ |
| ADR-05 | Kafka cho event inter-domain | Giảm phụ thuộc trực tiếp; đúng AGENTS.md §4.A.2 |
| ADR-06 | Keycloak (OAuth2/OIDC) + JIT provisioning; UUID nghiệp vụ riêng, ánh xạ qua `auth_identity` | Self-registration sẵn; password không nằm ở DB app; UUID tài khoản giữ nguyên khi đổi nhà cung cấp đăng nhập |
| ADR-07 | DTO bắt buộc + MapStruct | Không lộ JPA entity ở controller (AGENTS.md §4.A.1) |
| ADR-08 | Hexagonal (Ports & Adapters) cho cả hai service | Cô lập luật nghiệp vụ khỏi JPA/Kafka/Spring; test domain không cần DB; đổi hạ tầng chỉ thay adapter. Đánh đổi: thêm port/adapter/mapper |
| ADR-09 | DDD tactical (aggregate, value object, domain service, domain event) | Luật BR-01..24 nhiều và dễ bị lách nếu rải ở service; gói vào domain object để luật không vi phạm được. Bounded context đã có sẵn (`user`, `quest`) |
| ADR-10 | Transactional Outbox + Idempotent Consumer ngay từ MVP | Không mất sự kiện giữa DB commit và gửi Kafka khi retry; xử lý trùng không cộng lại thưởng. Đổi lại: số dư cập nhật bất đồng bộ, thêm bảng hạ tầng và job gửi/dọn |
| ADR-11 | Dọn Outbox sau 7 ngày kể từ `published_at`; giữ dấu vết chống trùng trong MVP | Giới hạn dữ liệu payload đã gửi, giữ khả năng nhận diện sự kiện cũ. Chỉ giữ ID, tên consumer và thời điểm xử lý trong `processed_event` |

## 10. Còn mở

- Schema MVP cho template, instance và Outbox đã chốt trong [database-schema.md](./database-schema.md). Rà `processed_event` và các bảng còn lại trước migration tương ứng; chưa có migration.
- HTTP contract của lát cắt ONCE, tên topic/key Kafka, cách ánh xạ UUID qua ranh giới service và nguồn múi giờ ban đầu cần cụ thể hóa trước adapter tương ứng. Xem [mvp-discussion.md](./mvp-discussion.md).
- Phiên bản cụ thể của Kafka, Redis, PostgreSQL image sẽ chốt khi dựng Docker Compose.
- Cấu trúc realm/client Keycloak (tên realm, client id, roles) chốt khi cấu hình auth.
- Theme trang đăng ký/đăng nhập: dùng trang Keycloak (theme lại) hay form riêng trong app — chốt ở giai đoạn frontend.
