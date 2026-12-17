package fr.insee.rmes.utils;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class EnvironmentPropertiesFinderTest {

    @Test
    void shouldFindByName() {

        MockEnvironment mockEnvironment = new MockEnvironment();
        mockEnvironment.setProperty("myKey", "myProperties");

        EnvironmentPropertiesFinder environmentPropertiesFinder = new EnvironmentPropertiesFinder(mockEnvironment);

        String response = environmentPropertiesFinder.findByName("myKey").toString();
        assertEquals("Optional[myProperties]", response);
    }
}
