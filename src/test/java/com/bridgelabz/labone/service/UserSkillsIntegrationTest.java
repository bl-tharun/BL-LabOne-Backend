package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.dto.response.UserSkillResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** New skill names on real TiDB, including when AUTO_INCREMENT has run past the SMALLINT id column. */
class UserSkillsIntegrationTest extends IntegrationTest {

    @Autowired
    AppUserService users;

    @Autowired
    AppUserRepository appUserRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void newSkillNamesAreSavedEvenWhenAutoIncrementIsOutOfRange() {
        AppUser ceo = new AppUser();
        ceo.setEmail("ceo-skills-it-" + UUID.randomUUID() + "@example.test");
        ceo.setFullName("Skills IT CEO");
        ceo.setDesignationCode("CEO");
        ceo.setLocationId("e11d9569-f075-11f1-95c0-d6fb7ec8ddca");
        ceo.setStatus("ACTIVE");
        ceo = appUserRepository.save(ceo);

        MeResponse ceoMe = new MeResponse(
                ceo.getId(), ceo.getFullName(), ceo.getEmail(),
                new MeResponse.DesignationSummary("CEO", "CEO", (short) 100, false),
                new MeResponse.ScopeSummary("ORG", "Organization-wide", ceo.getLocationId(), null),
                "dashboard");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(ceoMe, null, List.of()));

        try {
            jdbc.execute("ALTER TABLE skill AUTO_INCREMENT = 2000000");
            AppUserRequest request = new AppUserRequest();
            request.setEmail("skills-it@example.test");
            request.setFullName("Skills Test");
            request.setDesignationCode("SE");
            String id = users.createAppUser(request).getId();

            var response = users.updateSkills(id, List.of(skill("Skill-IT-A", 3), skill("Skill-IT-B", 4)));

            assertThat(response.getSkills()).extracting(UserSkillResponse::getSkillName)
                    .containsExactlyInAnyOrder("Skill-IT-A", "Skill-IT-B");
        } finally {
            SecurityContextHolder.clearContext();
            appUserRepository.deleteById(ceo.getId());
        }
    }

    private static UserSkillRequest skill(String name, int level) {
        UserSkillRequest request = new UserSkillRequest();
        request.setSkillName(name);
        request.setLevel((short) level);
        return request;
    }
}
