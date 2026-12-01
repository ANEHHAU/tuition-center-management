package com.tuition.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tuition.dto.*;
import com.tuition.entity.*;
import com.tuition.repository.*;
import com.tuition.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử toàn diện DB + Backend API + Security + Validation với quy mô 10-50 bản ghi mỗi loại:
 * - Xóa sạch bản ghi cũ
 * - Kiểm tra validation từng input & edge cases
 * - Tạo 10-50 bản ghi mỗi loại (Users, Courses, Groups, Enrollments, Sessions, Attendances, Invoices, Payments)
 * - Kiểm thử Edit -> Delete -> Re-add trên tất cả entity
 * - Kiểm thử phân quyền (RBAC), IDOR, SQLi, pagination biên
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class FullSystemDbBeValidationAndCrudTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @Autowired private FinancialArchiveRepository archiveRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private InvoiceDetailRepository invoiceDetailRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private AttendanceRepository attendanceRepository;
    @Autowired private SessionRepository sessionRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private TeacherStudentRepository teacherStudentRepository;
    @Autowired private GroupRepository groupRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private UserRepository userRepository;

    private User adminUser;
    private String adminToken;

    @BeforeEach
    void wipeAllDatabaseRecordsAndSeedAdmin() {
        // Xóa sạch toàn bộ dữ liệu theo đúng thứ tự ràng buộc khóa ngoại
        archiveRepository.deleteAllInBatch();
        auditLogRepository.deleteAllInBatch();
        paymentRepository.deleteAllInBatch();
        invoiceDetailRepository.deleteAllInBatch();
        invoiceRepository.deleteAllInBatch();
        attendanceRepository.deleteAllInBatch();
        sessionRepository.deleteAllInBatch();
        enrollmentRepository.deleteAllInBatch();
        teacherStudentRepository.deleteAllInBatch();
        groupRepository.deleteAllInBatch();
        courseRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();

        assertThat(userRepository.count()).isZero();
        assertThat(courseRepository.count()).isZero();
        assertThat(groupRepository.count()).isZero();
        assertThat(sessionRepository.count()).isZero();
        assertThat(attendanceRepository.count()).isZero();
        assertThat(invoiceRepository.count()).isZero();
        assertThat(paymentRepository.count()).isZero();

        adminUser = userRepository.save(User.builder()
                .username("admin_qa")
                .password(passwordEncoder.encode("admin123"))
                .role(Role.ADMIN)
                .fullName("Admin QA System")
                .email("admin_qa@tuition.local")
                .phone("0900000000")
                .status(UserStatus.ACTIVE)
                .build());
        adminToken = "Bearer " + jwtService.generateToken(adminUser);
    }

    @Test
    @DisplayName("Full Lifecycle: Wipe DB -> Validation -> Create 10-50 records each -> Edit -> Delete -> Re-add -> Security & SQLi")
    void fullSystemCrudValidationAndSecurityTest() throws Exception {
        // ==================== 1. VALIDATION INPUTS & BOUNDARY CHECKS ====================
        // Empty / invalid username / short password / bad email / bad phone
        mockMvc.perform(post("/api/admin/users")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"ab\",\"password\":\"123\",\"role\":\"STUDENT\",\"fullName\":\"\",\"email\":\"not-an-email\",\"phone\":\"abc<script>\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.phone").exists());

        // Malformed JSON / invalid enum -> must return 400 Bad Request, NEVER 500
        mockMvc.perform(post("/api/admin/users")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"user1\",\"role\":\"INVALID_ROLE\"}"))
                .andExpect(status().isBadRequest());

        // Cannot create a second ADMIN
        RegisterRequest secondAdminReq = new RegisterRequest("admin2", "admin123", Role.ADMIN, "Second Admin", "admin2@test.com", "0912345678", null, null, null);
        mockMvc.perform(post("/api/admin/users")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(secondAdminReq)))
                .andExpect(status().isBadRequest());

        // Cannot lock or delete the sole ADMIN account
        mockMvc.perform(put("/api/admin/users/" + adminUser.getId() + "/status?status=INACTIVE")
                .header("Authorization", adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/admin/users/" + adminUser.getId())
                .header("Authorization", adminToken))
                .andExpect(status().isBadRequest());

        // ==================== 2. CREATE 12 TEACHERS & 35 STUDENTS ====================
        List<Long> teacherIds = new ArrayList<>();
        List<String> teacherTokens = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            RegisterRequest req = new RegisterRequest(
                    "teacher_qa_" + i,
                    "pass123",
                    Role.TEACHER,
                    "Giáo viên QA " + i,
                    "teacher_qa_" + i + "@tuition.local",
                    "09110000" + String.format("%02d", i),
                    "Địa chỉ GV " + i,
                    "Ghi chú GV " + i,
                    null
            );
            MvcResult res = mockMvc.perform(post("/api/admin/users")
                    .header("Authorization", adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated())
                    .andReturn();
            JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
            long tid = node.get("id").asLong();
            teacherIds.add(tid);
            User tEntity = userRepository.findById(tid).orElseThrow();
            teacherTokens.add("Bearer " + jwtService.generateToken(tEntity));
        }

        List<Long> studentIds = new ArrayList<>();
        List<String> studentTokens = new ArrayList<>();
        for (int i = 1; i <= 35; i++) {
            RegisterRequest req = new RegisterRequest(
                    "student_qa_" + i,
                    "pass123",
                    Role.STUDENT,
                    "Học sinh QA " + i,
                    "student_qa_" + i + "@tuition.local",
                    "09220000" + String.format("%02d", i),
                    "Địa chỉ HS " + i,
                    "Ghi chú HS " + i,
                    null
            );
            MvcResult res = mockMvc.perform(post("/api/admin/users")
                    .header("Authorization", adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated())
                    .andReturn();
            JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
            long sid = node.get("id").asLong();
            studentIds.add(sid);
            User sEntity = userRepository.findById(sid).orElseThrow();
            studentTokens.add("Bearer " + jwtService.generateToken(sEntity));
        }

        assertThat(userRepository.count()).isEqualTo(1 + 12 + 35); // 48 users

        // Edit -> Lock -> Soft Delete -> Unlock user
        long firstStudentId = studentIds.get(0);
        UpdateUserRequest updateUserReq = new UpdateUserRequest("Học sinh QA 1 Edited", "student_qa_1_new@tuition.local", "0988776655", "New Addr", "Updated Note", null);
        mockMvc.perform(put("/api/admin/users/" + firstStudentId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateUserReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName", is("Học sinh QA 1 Edited")));

        mockMvc.perform(delete("/api/admin/users/" + firstStudentId).header("Authorization", adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/admin/users/" + firstStudentId + "/status?status=ACTIVE").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ACTIVE")));

        // Search by username, SQLi resilience, negative page/size safety
        mockMvc.perform(get("/api/admin/users?keyword=teacher_qa_12")
                .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(get("/api/admin/users?keyword=' OR '1'='1&page=-5&size=0")
                .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        // ==================== 3. COURSES (15 RECORDS) + VALIDATION + EDIT/DELETE/RE-ADD ====================
        String t1Token = teacherTokens.get(0);
        String t2Token = teacherTokens.get(1);

        // Validate course negative/zero price & blank name
        mockMvc.perform(post("/api/teacher/courses")
                .header("Authorization", t1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\",\"pricePerSession\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.pricePerSession").exists());

        List<Long> courseIds = new ArrayList<>();
        for (int i = 1; i <= 15; i++) {
            String tok = teacherTokens.get((i - 1) % teacherTokens.size());
            CourseRequest cReq = new CourseRequest("Khóa học QA " + i, new BigDecimal(50000 + i * 10000), "Mô tả khóa " + i, null, null, CourseStatus.ACTIVE, null);
            MvcResult res = mockMvc.perform(post("/api/teacher/courses")
                    .header("Authorization", tok)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(cReq)))
                    .andExpect(status().isCreated())
                    .andReturn();
            courseIds.add(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong());
        }
        assertThat(courseRepository.count()).isEqualTo(15);

        // Edit -> Delete -> Re-add SAME name for Teacher 1 course
        long c1Id = courseIds.get(0);
        CourseRequest cEditReq = new CourseRequest("Khóa học QA 1", new BigDecimal("120000"), "Updated desc", null, null, CourseStatus.ACTIVE, null);
        mockMvc.perform(put("/api/teacher/courses/" + c1Id)
                .header("Authorization", t1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cEditReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricePerSession", is(120000)));

        mockMvc.perform(delete("/api/teacher/courses/" + c1Id).header("Authorization", t1Token))
                .andExpect(status().isNoContent());

        // Re-add with exact same name "Khóa học QA 1" -> must succeed!
        CourseRequest cReaddReq = new CourseRequest("Khóa học QA 1", new BigDecimal("130000"), "Readded after delete", null, null, CourseStatus.ACTIVE, null);
        MvcResult cReaddRes = mockMvc.perform(post("/api/teacher/courses")
                .header("Authorization", t1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cReaddReq)))
                .andExpect(status().isCreated())
                .andReturn();
        long activeCourse1Id = objectMapper.readTree(cReaddRes.getResponse().getContentAsString()).get("id").asLong();
        courseIds.set(0, activeCourse1Id);

        // IDOR check: teacher2 cannot update teacher1's course
        mockMvc.perform(put("/api/teacher/courses/" + activeCourse1Id)
                .header("Authorization", t2Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cEditReq)))
                .andExpect(status().isForbidden());

        // ==================== 4. GROUPS (20 RECORDS) + VALIDATION + EDIT/DELETE/RE-ADD ====================
        // Validate endDate < startDate
        GroupRequest badDateGroup = new GroupRequest("Nhóm lỗi ngày", activeCourse1Id, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), GroupStatus.ACTIVE, "note");
        mockMvc.perform(post("/api/admin/groups")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(badDateGroup)))
                .andExpect(status().isBadRequest());

        List<Long> groupIds = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            long cid = courseIds.get((i - 1) % courseIds.size());
            GroupRequest gReq = new GroupRequest("Nhóm QA " + i, cid, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 6, 30), GroupStatus.ACTIVE, "Ghi chú nhóm QA " + i);
            MvcResult res = mockMvc.perform(post("/api/admin/groups")
                    .header("Authorization", adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(gReq)))
                    .andExpect(status().isCreated())
                    .andReturn();
            groupIds.add(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong());
        }
        assertThat(groupRepository.count()).isEqualTo(20);

        // Edit -> Delete -> Re-add same group name
        long g1Id = groupIds.get(0);
        GroupRequest gEditReq = new GroupRequest("Nhóm QA 1", activeCourse1Id, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 1), GroupStatus.ACTIVE, "Edited note");
        mockMvc.perform(put("/api/admin/groups/" + g1Id)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(gEditReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.note", is("Edited note")));

        mockMvc.perform(delete("/api/admin/groups/" + g1Id).header("Authorization", adminToken))
                .andExpect(status().isNoContent());

        MvcResult gReaddRes = mockMvc.perform(post("/api/admin/groups")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(gEditReq)))
                .andExpect(status().isCreated())
                .andReturn();
        long activeGroup1Id = objectMapper.readTree(gReaddRes.getResponse().getContentAsString()).get("id").asLong();
        groupIds.set(0, activeGroup1Id);

        // ==================== 5. ENROLLMENTS (45 RECORDS) + REMOVE/RE-ADD ====================
        int enrollCount = 0;
        for (int gIdx = 0; gIdx < groupIds.size(); gIdx++) {
            long gid = groupIds.get(gIdx);
            for (int sOffset = 0; sOffset < 3 && enrollCount < 45; sOffset++) {
                long sid = studentIds.get((gIdx * 2 + sOffset) % studentIds.size());
                EnrollmentRequest eReq = new EnrollmentRequest(sid, gid, LocalDate.of(2026, 10, 2));
                MvcResult eRes = mockMvc.perform(post("/api/admin/groups/" + gid + "/students")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(eReq)))
                        .andReturn();
                if (eRes.getResponse().getStatus() == 200) {
                    enrollCount++;
                }
            }
        }
        assertThat(enrollCount).isGreaterThanOrEqualTo(35);

        // Remove & Re-add student 0 to activeGroup1Id
        mockMvc.perform(delete("/api/admin/groups/" + activeGroup1Id + "/students/" + studentIds.get(0))
                .header("Authorization", adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/groups/" + activeGroup1Id + "/students")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new EnrollmentRequest(studentIds.get(0), activeGroup1Id, LocalDate.of(2026, 11, 1)))))
                .andExpect(status().isOk());

        // ==================== 6. SESSIONS (50 RECORDS) + VALIDATION + EDIT/DELETE/RE-ADD ====================
        // Validate endTime <= startTime on create & update
        SessionRequest badTimeSession = new SessionRequest(activeGroup1Id, LocalDate.of(2026, 11, 5), LocalTime.of(19, 0), LocalTime.of(18, 0), "P101", null, null);
        mockMvc.perform(post("/api/admin/sessions")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(badTimeSession)))
                .andExpect(status().isBadRequest());

        List<Long> sessionIds = new ArrayList<>();
        LocalDate baseDate = LocalDate.of(2026, 11, 1);
        for (int i = 0; i < 50; i++) {
            long gid = groupIds.get(i % groupIds.size());
            LocalDate d = baseDate.plusDays(i / groupIds.size());
            LocalTime st = LocalTime.of(18, 0);
            LocalTime et = LocalTime.of(20, 0);
            SessionRequest sReq = new SessionRequest(gid, d, st, et, "P" + (101 + (i % 10)), null, "Buổi " + (i + 1));
            MvcResult sRes = mockMvc.perform(post("/api/admin/sessions")
                    .header("Authorization", adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(sReq)))
                    .andExpect(status().isCreated())
                    .andReturn();
            sessionIds.add(objectMapper.readTree(sRes.getResponse().getContentAsString()).get("id").asLong());
        }
        assertThat(sessionRepository.count()).isEqualTo(50);

        // Edit -> Delete -> Re-add Session 0
        long s0Id = sessionIds.get(0);
        SessionRequest sEditReq = new SessionRequest(activeGroup1Id, LocalDate.of(2026, 11, 1), LocalTime.of(18, 0), LocalTime.of(20, 30), "P202-Edited", null, "Note edited");
        mockMvc.perform(put("/api/admin/sessions/" + s0Id)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sEditReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.room", is("P202-Edited")));

        mockMvc.perform(delete("/api/admin/sessions/" + s0Id).header("Authorization", adminToken))
                .andExpect(status().isNoContent());

        MvcResult sReaddRes = mockMvc.perform(post("/api/admin/sessions")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sEditReq)))
                .andExpect(status().isCreated())
                .andReturn();
        sessionIds.set(0, objectMapper.readTree(sReaddRes.getResponse().getContentAsString()).get("id").asLong());

        // ==================== 7. ATTENDANCES (ONLY 1=PRESENT / 0=ABSENT, 50+ RECORDS) ====================
        int attSavedCount = 0;
        for (int idx = 0; idx < 30; idx++) {
            long sid = sessionIds.get(idx);
            MvcResult getAttRes = mockMvc.perform(get("/api/admin/attendance?sessionId=" + sid)
                    .header("Authorization", adminToken))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode attList = objectMapper.readTree(getAttRes.getResponse().getContentAsString());
            if (attList.isArray() && attList.size() > 0) {
                List<AttendanceItemRequest> items = new ArrayList<>();
                for (int j = 0; j < attList.size(); j++) {
                    long stuId = attList.get(j).get("studentId").asLong();
                    AttendanceStatus st = (j % 4 == 3) ? AttendanceStatus.ABSENT : AttendanceStatus.PRESENT;
                    items.add(new AttendanceItemRequest(stuId, st, "QA Check " + idx));
                    attSavedCount++;
                }
                mockMvc.perform(post("/api/admin/attendance?sessionId=" + sid)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AttendanceRequest(items))))
                        .andExpect(status().isOk());
            }
        }
        assertThat(attSavedCount).isGreaterThanOrEqualTo(30);
        assertThat(attendanceRepository.count()).isGreaterThanOrEqualTo(30);

        // Cannot delete a session that already has attendance records
        mockMvc.perform(delete("/api/admin/sessions/" + sessionIds.get(0)).header("Authorization", adminToken))
                .andExpect(status().isBadRequest());

        // ==================== 8. INVOICES (10+ RECORDS) & PAYMENTS (PENDING -> CONFIRM / REJECT) ====================
        MvcResult genRes = mockMvc.perform(post("/api/admin/invoices/generate")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"month\":11,\"year\":2026}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode generatedInvoices = objectMapper.readTree(genRes.getResponse().getContentAsString());
        assertThat(generatedInvoices.size()).isGreaterThanOrEqualTo(10);

        long sampleInvId = generatedInvoices.get(0).get("id").asLong();
        long sampleInvStudentId = generatedInvoices.get(0).get("studentId").asLong();
        int studentTokenIdx = studentIds.indexOf(sampleInvStudentId);
        String sampleStudentToken = studentTokens.get(studentTokenIdx);
        BigDecimal totalAmt = new BigDecimal(generatedInvoices.get(0).get("totalAmount").asText());

        // Student notifies payment -> must be PENDING and MUST NOT increase paidAmount yet
        mockMvc.perform(post("/api/student/invoices/" + sampleInvId + "/notify-payment")
                .header("Authorization", sampleStudentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":50000,\"method\":\"BANK_TRANSFER\",\"note\":\"CK test\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/invoices/" + sampleInvId).header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paidAmount", closeTo(0.0, 0.01)));

        // Overpayment check -> rejected with 400
        mockMvc.perform(post("/api/admin/invoices/payments")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"invoiceId\":" + sampleInvId + ",\"amount\":" + totalAmt.add(new BigDecimal("1000")) + ",\"method\":\"CASH\",\"note\":\"Overpay\"}"))
                .andExpect(status().isBadRequest());

        // Admin confirms student's PENDING payment -> paidAmount updates & audit/archive recorded
        MvcResult payListRes = mockMvc.perform(get("/api/admin/invoices/" + sampleInvId + "/payments")
                .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status", is("PENDING")))
                .andReturn();
        long pendingPayId = objectMapper.readTree(payListRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        mockMvc.perform(post("/api/admin/invoices/payments/" + pendingPayId + "/confirm")
                .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CONFIRMED")));

        mockMvc.perform(get("/api/admin/invoices/" + sampleInvId).header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paidAmount", closeTo(50000.0, 0.01)));

        // Finalize invoice -> cannot regenerate or re-attend finalized period
        mockMvc.perform(post("/api/admin/invoices/" + sampleInvId + "/finalize")
                .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceStatus", is("FINALIZED")));

        mockMvc.perform(post("/api/admin/invoices/" + sampleInvId + "/regenerate")
                .header("Authorization", adminToken))
                .andExpect(status().isBadRequest());

        // Ghi nhận thanh toán trực tiếp cho 10 hóa đơn tiếp theo (đạt 10-50 bản ghi Payment)
        int paymentRecordsCreated = 1;
        for (int k = 1; k < generatedInvoices.size() && paymentRecordsCreated < 12; k++) {
            long invId = generatedInvoices.get(k).get("id").asLong();
            BigDecimal invAmt = new BigDecimal(generatedInvoices.get(k).get("totalAmount").asText());
            BigDecimal payAmt = invAmt.min(new BigDecimal("20000"));
            if (payAmt.compareTo(BigDecimal.ZERO) > 0) {
                mockMvc.perform(post("/api/admin/invoices/payments")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"invoiceId\":" + invId + ",\"amount\":" + payAmt + ",\"method\":\"CASH\",\"note\":\"QA batch payment " + k + "\"}"))
                        .andExpect(status().isOk());
                paymentRecordsCreated++;
            }
        }
        assertThat(paymentRepository.count()).isGreaterThanOrEqualTo(10);

        // ==================== 9. STUDENT API & SECURITY CHECKS ====================
        // Token cũ trước khi soft-delete phải bị thu hồi (401)
        mockMvc.perform(get("/api/student/courses/" + activeCourse1Id)
                .header("Authorization", studentTokens.get(0)))
                .andExpect(status().isUnauthorized());

        // Cấp lại token mới sau khi mở khóa tài khoản -> HS xem được chi tiết khóa học mình đã đăng ký
        String refreshedStudent0Token = "Bearer " + jwtService.generateToken(userRepository.findById(firstStudentId).orElseThrow());
        mockMvc.perform(get("/api/student/courses/" + activeCourse1Id)
                .header("Authorization", refreshedStudent0Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.course.id", is((int) activeCourse1Id)));

        // Student views dashboard, schedule, attendance, invoices
        mockMvc.perform(get("/api/student/dashboard/stats").header("Authorization", refreshedStudent0Token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/student/attendance").header("Authorization", refreshedStudent0Token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/student/invoices").header("Authorization", refreshedStudent0Token))
                .andExpect(status().isOk());

        // Admin reports endpoints
        mockMvc.perform(get("/api/admin/invoices/reports/revenue?from=2026-01-01T00:00:00&to=2026-12-31T23:59:59")
                .header("Authorization", adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/invoices/reports/debt")
                .header("Authorization", adminToken))
                .andExpect(status().isOk());

        // Student accessing admin/teacher endpoints -> 403 Forbidden
        mockMvc.perform(get("/api/admin/users").header("Authorization", sampleStudentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/teacher/students").header("Authorization", sampleStudentToken))
                .andExpect(status().isForbidden());

        // Student page bounds safety
        mockMvc.perform(get("/api/student/schedule?page=-1&size=0").header("Authorization", sampleStudentToken))
                .andExpect(status().isOk());

        // Audit logs & financial archives created
        assertThat(auditLogRepository.count()).isGreaterThan(0);
        assertThat(archiveRepository.count()).isGreaterThan(0);
    }
}
