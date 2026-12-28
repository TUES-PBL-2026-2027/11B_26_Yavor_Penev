package com.yavor.server;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import static org.assertj.core.api.Assertions.assertThat;

class ModularityTests {

    @Test
    void verifiesApplicationModuleStructure() {
        ApplicationModules.of(ServerApplication.class).verify();
    }

    @Test
    void excludesInfrastructurePackagesFromApplicationModules() {
        ApplicationModules modules = ApplicationModules.of(ServerApplication.class);

        assertThat(modules.getModuleByName("config")).isEmpty();
        assertThat(modules.getModuleByName("exception")).isEmpty();
    }

    @Test
    void detectsAuthModule() {
        ApplicationModules modules = ApplicationModules.of(ServerApplication.class);

        assertThat(modules.getModuleByName("auth")).isPresent();
    }

    @Test
    void detectsNotificationModule() {
        ApplicationModules modules = ApplicationModules.of(ServerApplication.class);

        assertThat(modules.getModuleByName("notification")).isPresent();
    }

    @Test
    void detectsTeamModule() {
        ApplicationModules modules = ApplicationModules.of(ServerApplication.class);

        assertThat(modules.getModuleByName("team")).isPresent();
    }

    @Test
    void detectsTaskModule() {
        ApplicationModules modules = ApplicationModules.of(ServerApplication.class);

        assertThat(modules.getModuleByName("task")).isPresent();
    }

    @Test
    void detectsChatModule() {
        ApplicationModules modules = ApplicationModules.of(ServerApplication.class);

        assertThat(modules.getModuleByName("chat")).isPresent();
    }

    @Test
    void detectsAdminModule() {
        ApplicationModules modules = ApplicationModules.of(ServerApplication.class);
        assertThat(modules.getModuleByName("admin")).isPresent();
    }
}
