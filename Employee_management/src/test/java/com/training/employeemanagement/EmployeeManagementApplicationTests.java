package com.training.employeemanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.training.employeemanagement.dto.EmployeeRequest;
import com.training.employeemanagement.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EmployeeManagementApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmployeeRepository employeeRepository;

    @BeforeEach
    void cleanDatabase() {
        employeeRepository.deleteAll();
    }

    private EmployeeRequest validEmployee(String email, String mobile) {
        EmployeeRequest req = new EmployeeRequest();
        req.setFirstName("Arun");
        req.setLastName("Kumar");
        req.setEmail(email);
        req.setMobileNumber(mobile);
        req.setDateOfBirth(LocalDate.of(1998, 5, 15));
        req.setGender("MALE");
        req.setDepartment("IT");
        req.setDesignation("Software Developer");
        req.setSalary(45000.00);
        req.setJoiningDate(LocalDate.now().plusDays(1));
        req.setEmploymentType("FULL_TIME");
        req.setExperience(3);
        req.setSkills(List.of("Java", "Spring Boot", "MongoDB"));
        req.setPinCode("600119");
        req.setAddress("Sholinganallur, Chennai, Tamil Nadu");
        return req;
    }

    @Test
    void contextLoads() {
    }

    @Test
    void fullEmployeeCrudAndFilterLifecycle_succeeds() throws Exception {
        // 1. Create -> 201 Created with MongoDB ObjectId
        MvcResult createResult = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEmployee("arun@gmail.com", "9876543210"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeId", notNullValue()))
                .andExpect(jsonPath("$.department").value("IT"))
                .andExpect(jsonPath("$.employmentType").value("FULL_TIME"))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String empId = createdJson.get("employeeId").asText();

        // 2. Get all -> 200 OK
        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // 3. Get by ID -> 200 OK
        mockMvc.perform(get("/api/employees/" + empId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("arun@gmail.com"));

        // 4. Filter by department & type -> 200 OK
        mockMvc.perform(get("/api/employees/department/it"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/employees/type/full_time"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // 5. Update -> 200 OK
        EmployeeRequest updated = validEmployee("arun@gmail.com", "9876543210");
        updated.setDesignation("Senior Developer");
        updated.setSalary(60000.00);

        mockMvc.perform(put("/api/employees/" + empId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.designation").value("Senior Developer"))
                .andExpect(jsonPath("$.salary").value(60000.0));

        // 6. Delete -> 204 No Content, then 404 Not Found
        mockMvc.perform(delete("/api/employees/" + empId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/employees/" + empId))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateEmailAndMobile_returnConflict409() throws Exception {
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEmployee("arun@gmail.com", "9876543210"))))
                .andExpect(status().isCreated());

        // Duplicate email
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEmployee("ARUN@gmail.com", "9123456789"))))
                .andExpect(status().isConflict());

        // Duplicate mobile
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEmployee("other@gmail.com", "9876543210"))))
                .andExpect(status().isConflict());
    }

    @Test
    void beanValidationFailures_returnBadRequest400() throws Exception {
        EmployeeRequest bad = validEmployee("invalid-email", "12345");
        bad.setPinCode("123");
        bad.setDateOfBirth(LocalDate.now().plusDays(1));
        bad.setJoiningDate(LocalDate.now().minusDays(1));
        bad.setSalary(5000.00);
        bad.setExperience(45);
        bad.setSkills(List.of("Java", "Spring", "MongoDB", "Docker", "React", "AWS"));

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.messages.email").exists())
                .andExpect(jsonPath("$.messages.mobileNumber").exists())
                .andExpect(jsonPath("$.messages.pinCode").exists())
                .andExpect(jsonPath("$.messages.dateOfBirth").exists())
                .andExpect(jsonPath("$.messages.joiningDate").exists())
                .andExpect(jsonPath("$.messages.salary").exists())
                .andExpect(jsonPath("$.messages.experience").exists())
                .andExpect(jsonPath("$.messages.skills").exists());
    }

    @Test
    void businessRuleViolations_returnBadRequest400() throws Exception {
        // Under 18
        EmployeeRequest underage = validEmployee("young@gmail.com", "9876543211");
        underage.setDateOfBirth(LocalDate.now().minusYears(16));
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(underage)))
                .andExpect(status().isBadRequest());

        // Invalid department
        EmployeeRequest badDept = validEmployee("dept@gmail.com", "9876543212");
        badDept.setDepartment("INVALID_DEPT");
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badDept)))
                .andExpect(status().isBadRequest());

        // Invalid gender
        EmployeeRequest badGender = validEmployee("gen@gmail.com", "9876543213");
        badGender.setGender("UNKNOWN");
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badGender)))
                .andExpect(status().isBadRequest());

        // Invalid employment type
        EmployeeRequest badType = validEmployee("type@gmail.com", "9876543214");
        badType.setEmploymentType("INTERN");
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badType)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownId_returnsNotFound404() throws Exception {
        mockMvc.perform(get("/api/employees/6744b0a1f1a2b3c4d5e6f999"))
                .andExpect(status().isNotFound());
    }
}
