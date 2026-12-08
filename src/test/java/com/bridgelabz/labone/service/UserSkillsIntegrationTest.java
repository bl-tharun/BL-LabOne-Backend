package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.UserSkillResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** New skill names on real TiDB, including when AUTO_INCREMENT has run past the SMALLINT id column. */
class UserSkillsIntegrationTest extends IntegrationTest {

    @Autowired
    AppUserService users;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void newSkillNamesAreSavedEvenWhenAutoIncrementIsOutOfRange() {
        jdbc.execute("ALTER TABLE skill AUTO_INCREMENT = 2000000");
        AppUserRequest request = new AppUserRequest();
        request.setEmail("skills-it@example.test");
        request.setFullName("Skills Test");
        request.setDesignationCode("SE");
        String id = users.createAppUser(request).getId();

        var response = users.updateSkills(id, List.of(skill("Skill-IT-A", 3), skill("Skill-IT-B", 4)));

        assertThat(response.getSkills()).extracting(UserSkillResponse::getSkillName)
                .containsExactlyInAnyOrder("Skill-IT-A", "Skill-IT-B");
    }

    private static UserSkillRequest skill(String name, int level) {
        UserSkillRequest request = new UserSkillRequest();
        request.setSkillName(name);
        request.setLevel((short) level);
        return request;
    }
}
