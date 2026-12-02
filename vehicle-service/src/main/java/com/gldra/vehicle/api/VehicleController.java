package com.gldra.vehicle.api;

import com.gldra.vehicle.api.dto.VehicleAvailabilityResponse;
import com.gldra.vehicle.api.dto.VehicleBlockRequest;
import com.gldra.vehicle.api.dto.VehicleBlockResponse;
import com.gldra.vehicle.api.dto.VehicleRequest;
import com.gldra.vehicle.api.dto.VehicleResponse;
import com.gldra.vehicle.domain.FuelType;
import com.gldra.vehicle.domain.Transmission;
import com.gldra.vehicle.domain.VehicleCategory;
import com.gldra.vehicle.domain.VehicleStatus;
import com.gldra.vehicle.security.JwtUser;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {
    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @GetMapping
    public List<VehicleResponse> search(@RequestParam(required = false) String query,
                                        @RequestParam(required = false) String city,
                                        @RequestParam(required = false) VehicleCategory category,
                                        @RequestParam(required = false) Transmission transmission,
                                        @RequestParam(required = false) FuelType fuel,
                                        @RequestParam(required = false) BigDecimal maxPrice,
                                        @RequestParam(required = false) Long agencyId,
                                        @RequestParam(required = false)
                                        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                        @RequestParam(required = false)
                                        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return vehicleService.search(query, city, category, transmission, fuel, maxPrice, agencyId,
                startDate, endDate);
    }

    @GetMapping("/featured")
    public List<VehicleResponse> featured(@RequestParam(defaultValue = "6") int limit) {
        return vehicleService.featured(limit);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('AGENCY')")
    public List<VehicleResponse> mine(@AuthenticationPrincipal JwtUser user) {
        return vehicleService.mine(user.userId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('AGENCY')")
    public VehicleResponse create(@AuthenticationPrincipal JwtUser user,
                                  @Valid @RequestBody VehicleRequest request) {
        return vehicleService.create(user.userId(), request);
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<VehicleResponse> adminList() {
        return vehicleService.adminList();
    }

    @GetMapping("/{id}")
    public VehicleResponse get(@PathVariable Long id) {
        return vehicleService.get(id);
    }

    @GetMapping("/{id}/availability")
    public VehicleAvailabilityResponse availability(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return vehicleService.availability(id, from, to);
    }

    @GetMapping("/{id}/blocks")
    @PreAuthorize("hasRole('AGENCY')")
    public List<VehicleBlockResponse> blocks(@AuthenticationPrincipal JwtUser user,
                                             @PathVariable Long id) {
        return vehicleService.listBlocks(user.userId(), id);
    }

    @PostMapping("/{id}/blocks")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('AGENCY')")
    public VehicleBlockResponse createBlock(@AuthenticationPrincipal JwtUser user,
                                            @PathVariable Long id,
                                            @Valid @RequestBody VehicleBlockRequest request) {
        return vehicleService.createBlock(user.userId(), id, request);
    }

    @DeleteMapping("/{id}/blocks/{blockId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('AGENCY')")
    public void deleteBlock(@AuthenticationPrincipal JwtUser user,
                            @PathVariable Long id,
                            @PathVariable Long blockId) {
        vehicleService.deleteBlock(user.userId(), id, blockId);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('AGENCY')")
    public VehicleResponse update(@AuthenticationPrincipal JwtUser user,
                                  @PathVariable Long id,
                                  @Valid @RequestBody VehicleRequest request) {
        return vehicleService.update(user.userId(), id, request);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('AGENCY')")
    public VehicleResponse updateStatus(@AuthenticationPrincipal JwtUser user,
                                        @PathVariable Long id,
                                        @RequestParam VehicleStatus status) {
        return vehicleService.updateStatus(user.userId(), id, status);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('AGENCY')")
    public void delete(@AuthenticationPrincipal JwtUser user, @PathVariable Long id) {
        vehicleService.delete(user.userId(), id);
    }
}
