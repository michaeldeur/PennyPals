package com.pennypals;

import com.pennypals.model.User;
import com.pennypals.model.UserProfile;
import com.pennypals.repository.UserProfileRepository;
import com.pennypals.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class Checkpoint1Tests {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Test
    @DisplayName("01. Test Spring Boot Application Context Loads")
    public void test01_ApplicationContextLoads() {
        assertThat(applicationContext).isNotNull();
        assertThat(applicationContext.containsBean("userRepository")).isTrue();
    }

    @Test
    @DisplayName("02. Test Landing Page Returns OK and Penny Pals Branding")
    public void test02_LandingPageReturnsOkAndBranding() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Penny Pals")));
    }

    @Test
    @DisplayName("03. Test Unauthenticated Landing Page Does Not Expose Pennies Badge")
    public void test03_UnauthenticatedLandingPageHidesPenniesBalance() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("pennies-badge-input")
                )));
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("04. Test Authenticated User Requests Landing Page")
    public void test04_AuthenticatedUserRequestsLandingPage() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"));
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("05. Test Shared Header and Footer Render on Protected View")
    public void test05_SharedHeaderAndFooterRender() throws Exception {
        mockMvc.perform(get("/aquarium"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Penny Pals")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("&copy; 2026 Penny Pals")));
    }

    @Test
    @DisplayName("06. Test Create and Retrieve New User Entity")
    public void test06_CreateAndRetrieveNewUser() {
        User newUser = new User();
        newUser.setUsername("cp1_student");
        newUser.setPassword("hashed_secret");
        newUser.setEmail("cp1_student@pennypals.com");
        newUser.setSecurityQuestion(1);
        newUser.setSecurityAnswer("Boise");

        User saved = userRepository.saveAndFlush(newUser);
        assertThat(saved.getId()).isNotNull();

        User fetched = userRepository.findByUsername("cp1_student").orElseThrow();
        assertThat(fetched.getEmail()).isEqualTo("cp1_student@pennypals.com");
    }

    @Test
    @DisplayName("07. Test User Unique Username Constraint Violation")
    public void test07_UserUniqueUsernameConstraintViolation() {
        User duplicateUsername = new User();
        duplicateUsername.setUsername("demo_user");
        duplicateUsername.setPassword("password123");
        duplicateUsername.setEmail("unique_cp1@pennypals.com");
        duplicateUsername.setSecurityQuestion(1);
        duplicateUsername.setSecurityAnswer("Blue");

        assertThrows(DataIntegrityViolationException.class, () -> {
            userRepository.saveAndFlush(duplicateUsername);
        });
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("08. Test UserProfile Linked by Foreign Key UserId")
    public void test08_UserProfileLinkedByUserId() {
        User demoUser = userRepository.findByUsername("demo_user").orElseThrow();
        UserProfile profile = userProfileRepository.findByUserId(demoUser.getId()).orElseThrow();

        assertThat(profile.getId()).isEqualTo(demoUser.getId());
        assertThat(profile.getPennies()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("09. Test Deployment Scripts Exist in Repository")
    public void test09_DeploymentScriptsExist() {
        assertThat(Files.exists(Path.of("start.sh"))).isTrue();
        assertThat(Files.exists(Path.of("deploy/setup-ec2.sh"))).isTrue();
        assertThat(Files.exists(Path.of("deploy/deploy.sh"))).isTrue();
    }

    @Test
    @DisplayName("10. Test Deploy Script Restarts Penny Pals Service and Checks Health")
    public void test10_DeployScriptConfiguresSystemdService() throws Exception {
        String deployScript = Files.readString(Path.of("deploy/deploy.sh"));
        assertThat(deployScript).contains("pennypals.service");
        assertThat(deployScript).contains("pennypals-0.0.1-SNAPSHOT.jar");
        assertThat(deployScript).contains("http://$HOST/");
    }
}