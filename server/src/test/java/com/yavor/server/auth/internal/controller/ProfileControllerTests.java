package com.yavor.server.auth.internal.controller;

import com.yavor.server.auth.api.AuthApi;
import com.yavor.server.auth.api.UserSummary;
import com.yavor.server.auth.internal.dto.request.LoginRequest;
import com.yavor.server.auth.internal.dto.request.RegisterRequest;
import com.yavor.server.auth.internal.dto.request.VerifyEmailRequest;
import com.yavor.server.auth.internal.entity.UserProfile;
import com.yavor.server.auth.internal.repository.UserProfileRepository;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.auth.internal.service.AuthService;
import com.yavor.server.auth.internal.service.AvatarService;
import com.yavor.server.notification.api.NotificationApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class ProfileControllerTests {

    @TempDir
    static Path storageDirectory;

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) {
        registry.add("media.storage.path", () -> storageDirectory.toString());
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private AuthService authService;

    @Autowired
    private AuthApi authApi;

    @Autowired
    private AvatarService avatarService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private NotificationApi notificationApi;

    private MockMvc mockMvc;
    private final List<UUID> createdUsers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @AfterEach
    void cleanUp() throws Exception {
        for (UUID userId : createdUsers) {
            UserProfile profile = userProfileRepository.findById(userId).orElseThrow();

            if (profile.getAvatarPath() != null) {
                Files.deleteIfExists(avatarPath(profile.getAvatarPath()));
            }

            userRepository.deleteById(userId);
        }
    }

    @Test
    void requiresAuthenticationForProfileAndAvatar() throws Exception {
        mockMvc.perform(get("/api/v1/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/profile/avatar")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/profile").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"New","lastName":"Name"}
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/profile/avatar")).andExpect(status().isUnauthorized());
    }

    @Test
    void readsAndUpdatesOnlyCurrentUsersProfile() throws Exception {
        TestUser firstUser = createUser();
        TestUser otherUser = createUser();

        mockMvc.perform(get("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(firstUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(firstUser.id().toString()))
                .andExpect(jsonPath("$.email").value(firstUser.email()))
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.lastName").value("User"))
                .andExpect(jsonPath("$.systemRole").value("USER"))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andExpect(jsonPath("$.customAvatar").value(false))
                .andExpect(jsonPath("$.avatarUrl").value("/api/v1/profile/avatar"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(patch("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(firstUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"  Updated  ","lastName":"  Name  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Updated"))
                .andExpect(jsonPath("$.lastName").value("Name"));

        assertThat(getProfile(firstUser).getFirstName()).isEqualTo("Updated");
        assertThat(getProfile(otherUser).getFirstName()).isEqualTo("Test");

        UserSummary summary = authApi.findUserByEmail(firstUser.email().toUpperCase(Locale.ROOT)).orElseThrow();
        assertThat(summary.userId()).isEqualTo(firstUser.id());
        assertThat(summary.firstName()).isEqualTo("Updated");
        assertThat(summary.active()).isTrue();
        assertThat(summary.emailVerified()).isTrue();
        assertThat(authApi.findUserById(firstUser.id())).contains(summary);
        assertThat(authApi.findUsersByIds(List.of(firstUser.id(), otherUser.id(), UUID.randomUUID())))
                .extracting(UserSummary::userId)
                .containsExactlyInAnyOrder(firstUser.id(), otherUser.id());
        assertThat(authApi.findUserById(UUID.randomUUID())).isEmpty();
        assertThat(authApi.findUsersByIds(List.of())).isEmpty();
    }

    @Test
    void updatesEachProfileNameIndependently() throws Exception {
        TestUser user = createUser();

        mockMvc.perform(patch("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"lastName":"Updated"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.lastName").value("Updated"));

        mockMvc.perform(patch("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"New"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("New"))
                .andExpect(jsonPath("$.lastName").value("Updated"));

        assertThat(getProfile(user).getFirstName()).isEqualTo("New");
        assertThat(getProfile(user).getLastName()).isEqualTo("Updated");
    }

    @Test
    void rejectsBlankProfileNamesAndEmptyUpdates() throws Exception {
        TestUser user = createUser();

        mockMvc.perform(patch("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":" ","lastName":""}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        assertThat(getProfile(user).getFirstName()).isEqualTo("Test");
        assertThat(getProfile(user).getLastName()).isEqualTo("User");
    }

    @Test
    void uploadsReplacesAndRemovesAvatar() throws Exception {
        TestUser user = createUser();

        getAvatar(user).andExpect(status().isOk()).andExpect(content().contentType("image/svg+xml"));
        uploadAvatar(user, imageFile("png", Color.BLUE)).andExpect(status().isNoContent());

        String oldAvatar = getProfile(user).getAvatarPath();
        assertThat(avatarPath(oldAvatar)).exists();

        MvcResult result = getAvatar(user).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG)).andReturn();
        BufferedImage uploaded = ImageIO.read(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()));
        assertThat(uploaded.getRGB(0, 0)).isEqualTo(Color.BLUE.getRGB());
        assertThat(authApi.getProfilePicture(user.id()).contentType()).isEqualTo(MediaType.IMAGE_PNG_VALUE);
        assertThat(authApi.findUserById(user.id()).orElseThrow().customAvatar()).isTrue();

        uploadAvatar(user, imageFile("jpg", Color.RED)).andExpect(status().isNoContent());

        String newAvatar = getProfile(user).getAvatarPath();
        assertThat(newAvatar).isNotEqualTo(oldAvatar);
        assertThat(avatarPath(oldAvatar)).doesNotExist();
        assertThat(avatarPath(newAvatar)).exists();
        getAvatar(user).andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(delete("/api/v1/profile/avatar").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isNoContent());

        assertThat(getProfile(user).getAvatarPath()).isNull();
        assertThat(avatarPath(newAvatar)).doesNotExist();
        getAvatar(user).andExpect(status().isOk()).andExpect(content().contentType("image/svg+xml"));
    }

    @Test
    void preservesPreviousAvatarWhenReplacementRollsBack() throws Exception {
        TestUser user = createUser();
        uploadAvatar(user, imageFile("png", Color.BLUE)).andExpect(status().isNoContent());
        String previousAvatar = getProfile(user).getAvatarPath();
        MockMultipartFile replacement = imageFile("png", Color.RED);

        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        String rolledBackAvatar = transaction.execute(status -> {
            avatarService.uploadAvatar(user.id(), replacement);
            String path = getProfile(user).getAvatarPath();
            assertThat(avatarPath(path)).exists();
            status.setRollbackOnly();
            return path;
        });

        assertThat(getProfile(user).getAvatarPath()).isEqualTo(previousAvatar);
        assertThat(avatarPath(previousAvatar)).exists();
        assertThat(avatarPath(rolledBackAvatar)).doesNotExist();
    }

    @Test
    void rejectsInvalidAvatarWithoutReplacingExistingImage() throws Exception {
        TestUser user = createUser();
        uploadAvatar(user, imageFile("png", Color.BLUE)).andExpect(status().isNoContent());
        String previousAvatar = getProfile(user).getAvatarPath();

        MockMultipartFile invalidFile = new MockMultipartFile("file", "fake.png", "image/png", "invalid image".getBytes());
        uploadAvatar(user, invalidFile).andExpect(status().isUnsupportedMediaType());

        assertThat(getProfile(user).getAvatarPath()).isEqualTo(previousAvatar);
        assertThat(avatarPath(previousAvatar)).exists();
    }

    private TestUser createUser() {
        String email = "profile-test-" + UUID.randomUUID() + "@example.com";
        String password = "Password123";
        authService.registerUser(new RegisterRequest("Test", "User", email, password));

        UUID userId = userRepository.findByEmail(email).orElseThrow().getId();
        createdUsers.add(userId);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));
        authService.verifyEmail(new VerifyEmailRequest(email, captor.getValue()));

        String token = authService.loginUser(new LoginRequest(email, password)).response().accessToken();
        return new TestUser(userId, email, token);
    }

    private UserProfile getProfile(TestUser user) {
        return userProfileRepository.findById(user.id()).orElseThrow();
    }

    private ResultActions getAvatar(TestUser user) throws Exception {
        return mockMvc.perform(get("/api/v1/profile/avatar").header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    private ResultActions uploadAvatar(TestUser user, MockMultipartFile file) throws Exception {
        return mockMvc.perform(multipart(HttpMethod.PUT, "/api/v1/profile/avatar")
                .file(file)
                .header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    private MockMultipartFile imageFile(String format, Color color) throws Exception {
        BufferedImage image = new BufferedImage(80, 60, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                image.setRGB(x, y, color.getRGB());
            }
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, format, output);

        return new MockMultipartFile("file", "avatar." + format, "image/" + format, output.toByteArray());
    }

    private Path avatarPath(String fileName) {
        return storageDirectory.resolve("avatars").resolve(fileName);
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(UUID id, String email, String accessToken) {}
}
