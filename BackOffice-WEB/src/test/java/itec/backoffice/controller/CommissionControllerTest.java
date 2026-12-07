package itec.backoffice.controller;

import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.Semester;
import itec.backoffice.model.Subject;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.model.User;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.CommissionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CommissionController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class CommissionControllerTest {

    private static final String BODY = "{\"subjectId\":1,\"semesterId\":2,\"teacherId\":3}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CommissionService commissionService;

    private static Commission commission() {
        Subject subject = new Subject();
        subject.setId(1L);
        subject.setCode("MAT1");
        Semester semester = new Semester();
        semester.setId(2L);
        User user = new User();
        user.setName("Ada");
        user.setLastName("Lovelace");
        Teacher teacher = new Teacher();
        teacher.setId(3L);
        teacher.setUser(user);
        Commission c = new Commission();
        c.setId(9L);
        c.setSubject(subject);
        c.setSemester(semester);
        c.setTeacher(teacher);
        return c;
    }

    @Test
    void staffCreatesCommissionInsideEnvelope() throws Exception {
        when(commissionService.create(1L, 2L, 3L)).thenReturn(commission());

        mvc.perform(post("/commissions").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.meta.operation").value("Comisión creada"))
                .andExpect(jsonPath("$.data.id").value(9))
                .andExpect(jsonPath("$.data.teacherName").value("Ada Lovelace"))
                .andExpect(jsonPath("$.data.attendanceClosed").value(false));
    }

    @Test
    void studentCannotCreateCommission() throws Exception {
        mvc.perform(post("/commissions").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(commissionService);
    }

    @Test
    void teacherListsCommissions() throws Exception {
        when(commissionService.list(1L, null)).thenReturn(List.of(commission()));

        mvc.perform(get("/commissions").param("subjectId", "1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].subjectCode").value("MAT1"));
    }

    @Test
    void teacherCannotAssignTeacher() throws Exception {
        mvc.perform(put("/commissions/9/teacher").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teacherId\":3}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void inactiveTeacherAssignmentReturns400() throws Exception {
        when(commissionService.assignTeacher(9L, 3L)).thenThrow(new BusinessRuleException("El profesor está inactivo"));

        mvc.perform(put("/commissions/9/teacher").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teacherId\":3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("El profesor está inactivo"));
    }

    @Test
    void teacherListsCommissionSchedules() throws Exception {
        TimeSlot slot = new TimeSlot();
        slot.setId(4L);
        ClassSchedule schedule = new ClassSchedule();
        schedule.setId(11L);
        schedule.setCommission(commission());
        schedule.setDayOfWeek(DayOfWeek.TUESDAY);
        schedule.setTimeSlots(Set.of(slot));
        when(commissionService.schedules(9L)).thenReturn(List.of(schedule));

        mvc.perform(get("/commissions/9/schedules").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("GET"))
                .andExpect(jsonPath("$.meta.operation").value("Horarios listados"))
                .andExpect(jsonPath("$.data[0].id").value(11))
                .andExpect(jsonPath("$.data[0].commissionId").value(9))
                .andExpect(jsonPath("$.data[0].dayOfWeek").value("TUESDAY"))
                .andExpect(jsonPath("$.data[0].timeSlotIds[0]").value(4));
    }

    @Test
    void studentCannotListCommissionSchedules() throws Exception {
        mvc.perform(get("/commissions/9/schedules").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(commissionService);
    }
}
