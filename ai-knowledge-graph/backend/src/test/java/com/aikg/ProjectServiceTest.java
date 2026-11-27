package com.aikg;

import com.aikg.model.entity.ProjectEntity;
import com.aikg.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class ProjectServiceTest {
    @Autowired
    private ProjectService projectService;

    @Test
    public void testCreate() {
        try {
            ProjectEntity p = projectService.createProject("test_from_test", "test desc", "", "", "");
            System.out.println("SUCCESS: " + p.getId());
        } catch (Exception e) {
            e.printStackTrace();
            throw e;
        }
    }
}
