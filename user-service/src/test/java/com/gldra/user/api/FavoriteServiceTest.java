package com.gldra.user.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.user.domain.FavoriteVehicle;
import com.gldra.user.domain.FavoriteVehicleRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class FavoriteServiceTest {
    @Mock
    private FavoriteVehicleRepository favoriteVehicleRepository;

    private FavoriteService favoriteService;

    @BeforeEach
    void setUp() {
        favoriteService = new FavoriteService(favoriteVehicleRepository);
    }

    @Test
    void listMapsVehicleIds() {
        FavoriteVehicle favorite = favorite(2L, 7L);
        when(favoriteVehicleRepository.findByUserIdOrderByCreatedAtDesc(2L))
                .thenReturn(List.of(favorite));

        List<UserDtos.FavoriteResponse> favorites = favoriteService.list(2L);

        assertThat(favorites).hasSize(1);
        assertThat(favorites.get(0).vehicleId()).isEqualTo(7L);
    }

    @Test
    void addReturnsExistingFavoriteWithoutSaving() {
        FavoriteVehicle favorite = favorite(2L, 7L);
        when(favoriteVehicleRepository.findByUserIdAndVehicleId(2L, 7L))
                .thenReturn(Optional.of(favorite));

        UserDtos.FavoriteResponse response = favoriteService.add(2L, 7L);

        assertThat(response.vehicleId()).isEqualTo(7L);
        verify(favoriteVehicleRepository, never()).save(any(FavoriteVehicle.class));
    }

    @Test
    void addCreatesFavorite() {
        when(favoriteVehicleRepository.findByUserIdAndVehicleId(2L, 7L))
                .thenReturn(Optional.empty());
        when(favoriteVehicleRepository.save(any(FavoriteVehicle.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        favoriteService.add(2L, 7L);

        ArgumentCaptor<FavoriteVehicle> captor = ArgumentCaptor.forClass(FavoriteVehicle.class);
        verify(favoriteVehicleRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(2L);
        assertThat(captor.getValue().getVehicleId()).isEqualTo(7L);
    }

    @Test
    void removeDelegatesToRepository() {
        favoriteService.remove(2L, 7L);

        verify(favoriteVehicleRepository).deleteByUserIdAndVehicleId(2L, 7L);
    }

    @Test
    void rejectsInvalidVehicleId() {
        assertThatThrownBy(() -> favoriteService.add(2L, 0L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private FavoriteVehicle favorite(Long userId, Long vehicleId) {
        FavoriteVehicle favorite = new FavoriteVehicle();
        favorite.setUserId(userId);
        favorite.setVehicleId(vehicleId);
        return favorite;
    }
}
