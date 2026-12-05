package ch.giuruss.boatapp.boat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BoatServiceTest {

	@Mock
	private BoatRepository boatRepository;

	@InjectMocks
	private BoatService boatService;

	@Test
	void listKeepsPageNumberAndSizeButAlwaysUsesTheFixedOrder() {
		when(boatRepository.findAll(any(Pageable.class))).thenReturn(Page.empty());

		boatService.list(PageRequest.of(2, 5, Sort.by("name")));

		ArgumentCaptor<Pageable> request = ArgumentCaptor.forClass(Pageable.class);
		verify(boatRepository).findAll(request.capture());
		assertThat(request.getValue().getPageNumber()).isEqualTo(2);
		assertThat(request.getValue().getPageSize()).isEqualTo(5);
		assertThat(request.getValue().getSort())
				.isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
	}

	@Test
	void listMapsEntitiesToResponses() {
		Instant createdAt = Instant.parse("2026-12-04T10:15:30.123456Z");
		Boat boat = new Boat("Sea Breeze", "A small sailing boat", createdAt);
		ReflectionTestUtils.setField(boat, "id", 7L);
		Pageable pageable = PageRequest.of(0, 10);
		when(boatRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(boat), pageable, 1));

		Page<BoatResponse> page = boatService.list(pageable);

		assertThat(page.getContent())
				.containsExactly(new BoatResponse(7L, "Sea Breeze", "A small sailing boat", createdAt));
		assertThat(page.getTotalElements()).isEqualTo(1);
	}

	@Test
	void getReturnsTheBoat() {
		Instant createdAt = Instant.parse("2026-12-04T10:15:30.123456Z");
		Boat boat = new Boat("Sea Breeze", "A small sailing boat", createdAt);
		ReflectionTestUtils.setField(boat, "id", 7L);
		when(boatRepository.findById(7L)).thenReturn(Optional.of(boat));

		assertThat(boatService.get(7L))
				.isEqualTo(new BoatResponse(7L, "Sea Breeze", "A small sailing boat", createdAt));
	}

	@Test
	void getOfAnUnknownIdThrowsBoatNotFound() {
		when(boatRepository.findById(42L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> boatService.get(42L))
				.isInstanceOfSatisfying(BoatNotFoundException.class,
						e -> assertThat(e.getBody().getDetail()).isEqualTo("Boat 42 does not exist."));
	}

}
