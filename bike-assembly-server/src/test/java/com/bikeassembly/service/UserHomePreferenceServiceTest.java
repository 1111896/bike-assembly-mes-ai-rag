package com.bikeassembly.service;

import com.bikeassembly.dto.HomePreferenceDTO;
import com.bikeassembly.entity.UserHomePreference;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.UserHomePreferenceMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserHomePreferenceServiceTest {
    private final UserHomePreferenceMapper mapper = mock(UserHomePreferenceMapper.class);
    private final UserHomePreferenceService service = new UserHomePreferenceService(mapper, new ObjectMapper());

    @Test
    void readsOnlyTheRequestedUsersPreference() {
        UserHomePreference preference = new UserHomePreference();
        preference.setUserId(42L);
        preference.setShortcutKeys("[\"inspection\",\"workOrder\"]");
        when(mapper.findByUserId(42L)).thenReturn(preference);

        assertEquals(List.of("inspection", "workOrder"), service.get(42L).getShortcutKeys());
        verify(mapper).findByUserId(42L);
    }

    @Test
    void storesOrderedKeysForTheAuthenticatedUser() {
        HomePreferenceDTO dto = new HomePreferenceDTO();
        dto.setShortcutKeys(List.of("inspection", "aiAssistant", "workOrder"));

        assertEquals(List.of("inspection", "aiAssistant", "workOrder"), service.save(42L, dto).getShortcutKeys());
        ArgumentCaptor<UserHomePreference> captor = ArgumentCaptor.forClass(UserHomePreference.class);
        verify(mapper).savePreference(captor.capture());
        assertEquals(42L, captor.getValue().getUserId());
        assertEquals("[\"inspection\",\"aiAssistant\",\"workOrder\"]", captor.getValue().getShortcutKeys());
    }

    @Test
    void rejectsUnknownAndDuplicateKeys() {
        HomePreferenceDTO unknown = new HomePreferenceDTO();
        unknown.setShortcutKeys(List.of("admin"));
        assertThrows(BaseException.class, () -> service.save(42L, unknown));

        HomePreferenceDTO duplicate = new HomePreferenceDTO();
        duplicate.setShortcutKeys(List.of("workOrder", "workOrder"));
        assertThrows(BaseException.class, () -> service.save(42L, duplicate));
    }

    @Test
    void emptyPreferenceAllowsClientsToUsePermissionBasedDefaults() {
        when(mapper.findByUserId(42L)).thenReturn(null);

        assertEquals(List.of(), service.get(42L).getShortcutKeys());
    }
}
