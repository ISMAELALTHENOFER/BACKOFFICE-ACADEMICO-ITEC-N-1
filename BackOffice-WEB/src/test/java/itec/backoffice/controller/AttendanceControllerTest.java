package itec.backoffice.controller;

import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Enrollment;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.AttendanceService;
import itec.backoffice.service.AttendanceService.AttendanceHistory;
import itec.backoffice.service.AttendanceService.Mark;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AttendanceController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class AttendanceControllerTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);
    private static final String REGISTER =
            "{\"scheduleId\":5,\"date\":\"2026-03-02\",\"marks\":[{\"enrollmentId\":7,\"status\":\"PRESENT\"}]}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AttendanceService attendanceService;

    private static Attendance attendance(AttendanceStatus status) {
        Enrollment e = new Enrollment();
        e.setId(7L);
        ClassSchedule s = new ClassSchedule();
        s.setId(5L);
        Attendance a = new Attendance();
        a.setId(1L);
        a.setEnrollment(e);
        a.setSchedule(s);
        a.setDate(MONDAY);
        a.setStatus(status);
        return a;
    }

    @Test
    void teacherRegistersAttendanceInsideEnvelope() throws Exception {
        when(attendanceService.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT))))
                .thenReturn(List.of(attendance(AttendanceStatus.PRESENT)));

        mvc.perform(post("/attendance").contentType(MediaType.APPLICATION_JSON).content(REGISTER)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.data[0].status").value("PRESENT"))
                .andExpect(jsonPath("$.data[0].date").value("2026-03-02"));
    }

    @Test
    void staffCannotRegisterAttendance() throws Exception {
        mvc.perform(post("/attendance").contentType(MediaType.APPLICATION_JSON).content(REGISTER)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void registerOnClosedAttendanceReturns409() throws Exception {
        when(attendanceService.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT))))
                .thenThrow(new ConflictException("La asistencia de esta comisión está cerrada"));

        mvc.perform(post("/attendance").contentType(MediaType.APPLICATION_JSON).content(REGISTER)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0]").value("La asistencia de esta comisión está cerrada"));
    }

    @Test
    void justifyWithoutReasonReturns400() throws Exception {
        when(attendanceService.justify(1L, "", null)).thenThrow(new BusinessRuleException("Debe indicar un motivo"));

        mvc.perform(put("/attendance/1/justification").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void historyWithoutRecordsReportsCondition() throws Exception {
        Enrollment e = new Enrollment();
        e.setId(7L);
        when(attendanceService.history(7L))
                .thenReturn(new AttendanceHistory(e, 0, 0, 0, 0, null, "NO_RECORDS", List.of()));

        mvc.perform(get("/enrollments/7/attendance")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("GET"))
                .andExpect(jsonPath("$.data.condition").value("NO_RECORDS"))
                .andExpect(jsonPath("$.data.classesHeld").value(0));
    }

    @Test
    void teacherCannotReopenAttendance() throws Exception {
        mvc.perform(post("/commissions/1/attendance/reopen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"mistake\"}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffReopensAttendance() throws Exception {
        when(attendanceService.reopen(1L, "mistake")).thenReturn(List.of());

        mvc.perform(post("/commissions/1/attendance/reopen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"mistake\"}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.operation").value("Asistencia reabierta"));
    }

    @Test
    void studentCannotCloseAttendance() throws Exception {
        mvc.perform(post("/commissions/1/attendance/close")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))))
                .andExpect(status().isForbidden());
    }
}
