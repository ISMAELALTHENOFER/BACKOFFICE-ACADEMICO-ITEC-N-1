package itec.backoffice.controller;

import itec.backoffice.model.Semester;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.AcademicOfferService;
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

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AcademicOfferController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class AcademicOfferControllerTest {

    private static final LocalDate MARCH = LocalDate.of(2026, 3, 1);
    private static final LocalDate JULY = LocalDate.of(2026, 7, 1);
    private static final String BODY =
            "{\"year\":2026,\"number\":1,\"startDate\":\"2026-03-01\",\"endDate\":\"2026-07-01\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AcademicOfferService academicOfferService;

    @Test
    void staffCreatesSemesterInsideEnvelope() throws Exception {
        Semester s = new Semester();
        s.setId(4L);
        s.setYear(2026);
        s.setNumber(1);
        s.setStartDate(MARCH);
        s.setEndDate(JULY);
        when(academicOfferService.createSemester(2026, 1, MARCH, JULY)).thenReturn(s);

        mvc.perform(post("/semesters").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.meta.operation").value("Semester created"))
                .andExpect(jsonPath("$.data.id").value(4))
                .andExpect(jsonPath("$.data.endDate").value("2026-07-01"));
    }

    @Test
    void studentCannotCreateSemester() throws Exception {
        mvc.perform(post("/semesters").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(academicOfferService);
    }

    @Test
    void duplicateSemesterReturns409() throws Exception {
        when(academicOfferService.createSemester(2026, 1, MARCH, JULY))
                .thenThrow(new ConflictException("A semester already exists for that year and number"));

        mvc.perform(post("/semesters").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0]").value("A semester already exists for that year and number"));
    }
}
