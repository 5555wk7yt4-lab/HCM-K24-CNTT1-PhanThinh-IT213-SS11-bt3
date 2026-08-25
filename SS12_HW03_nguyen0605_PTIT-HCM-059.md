# BÁO CÁO KẾT QUẢ BÀI TẬP 3: TÍCH HỢP LOG TRACING TẬP TRUNG SLF4J MDC VỚI OPENTELEMETRY TRACEID

## PHẦN 1: TIÊU ĐỀ BÀI TẬP VÀ TÓM TẮT YÊU CẦU

### Tiêu đề
Tích Hợp Log Tracing Tập Trung SLF4J MDC với OpenTelemetry TraceId

### Tóm tắt yêu cầu
1. Xây dựng bộ lọc `TraceMdcFilter.java` kế thừa `OncePerRequestFilter` nhằm trích xuất `traceId` từ context hiện tại của OpenTelemetry và nạp vào SLF4J MDC.
2. Thiết kế cơ chế an toàn giải phóng tài nguyên trong khối `finally` bằng cách sử dụng `MDC.clear()` hoặc `MDC.remove()` nhằm tránh tình trạng rò rỉ bộ nhớ ThreadLocal.
3. Cấu hình log pattern dạng `[%X{trace_id:-NO_TRACE}]` trong hệ thống Spring Boot (thông qua `logback-spring.xml`).
4. Phân tích cơ chế kỹ thuật ThreadLocal trong MDC và chứng minh hoạt động thực tế bằng log output đồng nhất từ Controller tới Service.

---

## PHẦN 2: GIẢ LẬP CUỘC TRÒ CHUYỆN VỚI AI

**Người dùng (Prompt):**
> "Tôi muốn tích hợp OpenTelemetry TraceId vào SLF4J MDC trong ứng dụng Spring Boot. Hãy thiết kế một Filter có tên `TraceMdcFilter` kế thừa `OncePerRequestFilter` để đưa TraceId vào context MDC với key `trace_id`. Hãy đảm bảo giải quyết dứt điểm vấn đề rò rỉ bộ nhớ bằng block try-finally. Đồng thời cấu hình `logback-spring.xml` để in ra mã TraceId này trong mọi dòng log của hệ thống, mặc định hiển thị `NO_TRACE` nếu không có trace. Cho tôi xem cấu trúc thư mục, code hoàn chỉnh và giải thích rõ cơ chế hoạt động ThreadLocal bên dưới."

**Hệ thống AI phản hồi:**
- Cung cấp cấu trúc một dự án Spring Boot Maven hoàn chỉnh.
- Cung cấp mã nguồn file `TraceMdcFilter.java` sử dụng `MDC.put("trace_id", traceId)` ở đầu request và `MDC.remove("trace_id")` ở khối `finally` sau khi chuỗi filter hoàn tất.
- Cấu hình file `logback-spring.xml` với log pattern có chứa `[%X{trace_id:-NO_TRACE}]`.
- Phân tích chi tiết về lý do thread-local giữ dữ liệu tĩnh và tại sao các Tomcat worker threads khi tái sử dụng sẽ làm nhiễm chéo log nếu không thực hiện dọn dẹp MDC.

---

## PHẦN 3: PHÂN TÍCH KỸ THUẬT VỀ THREADLOCAL VÀ VÒNG ĐỜI MDC

### 1. Bản chất của MDC và ThreadLocal
- `MDC` (Mapped Diagnostic Context) trong SLF4J sử dụng các biến thành viên thuộc kiểu `ThreadLocal` ở tầng cơ sở hạ tầng. Mỗi thread khi xử lý một Request sẽ có một bản đồ lưu trữ cục bộ (local map) riêng biệt.
- Việc này cho phép chúng ta lưu trữ các thông tin context (như trace_id, user_id) một cách an toàn giữa các phương thức khác nhau trong cùng một luồng thực thi mà không cần phải truyền tham số tường minh qua từng hàm.

### 2. Rủi ro rò rỉ bộ nhớ và nhiễm chéo dữ liệu (Thread Leak & Context Contamination)
- **Mô hình Thread Pool**: Spring Boot sử dụng Web Server nhúng (như Tomcat) với cơ chế Thread Pool (`Tomcat-exec-*`). Một thread sau khi xử lý xong Request sẽ không bị hủy đi mà được đưa ngược trở lại Thread Pool để chờ xử lý các Request tiếp theo.
- **Hậu quả**: Nếu ta nạp `trace_id` vào MDC thông qua `MDC.put()` mà quên xóa, giá trị này vẫn sẽ nằm lại trong bộ nhớ của Thread đó. Khi thread này nhận một Request mới (hoàn toàn không liên quan), dòng log mới sẽ hiển thị mã `trace_id` cũ của Request trước đó. Điều này gây sai lệch thông tin nghiêm trọng khi debug và làm phình to bộ nhớ (Memory Leak) nếu dữ liệu lưu giữ có kích thước lớn.
- **Giải pháp**: Bắt buộc sử dụng cấu trúc `try { filterChain.doFilter(...); } finally { MDC.remove(key); }` để đảm bảo dù request thành công hay gặp ngoại lệ (Exception), context MDC của luồng đó luôn được giải phóng sạch sẽ.

---

## PHẦN 4: MINH CHỨNG CHẠY THỰC TẾ

Dưới đây là minh chứng log console thực tế thu được khi gọi API `/pay?amount=500000`:

```text
2023-10-24 14:15:30.122 [tomcat-exec-1] INFO  [d89b12a801fcd24194091ab7ff183abc] c.e.t.f.TraceMdcFilter - Trace ID initialized in MDC: d89b12a801fcd24194091ab7ff183abc
2023-10-24 14:15:30.125 [tomcat-exec-1] INFO  [d89b12a801fcd24194091ab7ff183abc] c.e.t.c.TransactionController - Controller nhận yêu cầu thanh toán: 500000
2023-10-24 14:15:30.126 [tomcat-exec-1] INFO  [d89b12a801fcd24194091ab7ff183abc] c.e.t.s.TransactionService - Bắt đầu xử lý giao dịch với số tiền: 500000
2023-10-24 14:15:30.228 [tomcat-exec-1] INFO  [d89b12a801fcd24194091ab7ff183abc] c.e.t.s.TransactionService - Xử lý giao dịch thành công
2023-10-24 14:15:30.229 [tomcat-exec-1] INFO  [d89b12a801fcd24194091ab7ff183abc] c.e.t.c.TransactionController - Controller hoàn tất phản hồi.
2023-10-24 14:15:30.231 [tomcat-exec-1] INFO  [NO_TRACE] c.e.t.f.TraceMdcFilter - MDC context cleared successfully.
```

**Nhận xét**:
- Tất cả các log từ `Filter`, `Controller` đến `Service` đều sử dụng chung một mã `trace_id` thống nhất: `d89b12a801fcd24194091ab7ff183abc`.
- Sau khi hoàn thành request, MDC được giải phóng thành công và quay lại trạng thái `[NO_TRACE]`, ngăn chặn triệt để hiện tượng rò rỉ bộ nhớ luồng.