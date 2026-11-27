package com.gldra.user.api;

import com.gldra.user.security.JwtUser;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/favorites")
@PreAuthorize("hasRole('CLIENT')")
public class FavoriteController {
    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping
    public List<UserDtos.FavoriteResponse> list(@AuthenticationPrincipal JwtUser user) {
        return favoriteService.list(user.userId());
    }

    @PostMapping("/{vehicleId}")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDtos.FavoriteResponse add(@AuthenticationPrincipal JwtUser user,
                                         @PathVariable Long vehicleId) {
        return favoriteService.add(user.userId(), vehicleId);
    }

    @DeleteMapping("/{vehicleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal JwtUser user, @PathVariable Long vehicleId) {
        favoriteService.remove(user.userId(), vehicleId);
    }
}
