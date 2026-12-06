package ch.giuruss.boatapp.boat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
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

	/** Nanosecond precision, finer than PostgreSQL's microseconds, to check the truncation. */
	private static final Instant NOW = Instant.parse("2026-12-05T09:30:15.123456789Z");

	@Mock
	private BoatRepository boatRepository;

	private BoatService boatService;

	@BeforeEach
	void createService() {
		boatService = new BoatService(boatRepository, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void listKeepsPageNumberAndSizeButAlwaysUsesTheFixedOrder() {
		when(boatRepository.findAll(any(Pageable.class))).thenReturn(Page.empty());

		boatService.list(null, PageRequest.of(2, 5, Sort.by("name")));

		ArgumentCaptor<Pageable> request = ArgumentCaptor.forClass(Pageable.class);
		verify(boatRepository).findAll(request.capture());
		assertThat(request.getValue().getPageNumber()).isEqualTo(2);
		assertThat(request.getValue().getPageSize()).isEqualTo(5);
		assertThat(request.getValue().getSort())
				.isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "   ", "\t\n" })
	void listWithAMissingOrBlankSearchListsEveryBoat(String search) {
		when(boatRepository.findAll(any(Pageable.class))).thenReturn(Page.empty());

		boatService.list(search, PageRequest.of(0, 10));

		verify(boatRepository).findAll(any(Pageable.class));
		verify(boatRepository, never()).findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCase(any(), any(),
				any());
	}

	@Test
	void listWithASearchLooksForTheTrimmedTextInTheFixedOrder() {
		when(boatRepository.findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCase(any(), any(), any()))
			.thenReturn(Page.empty());

		boatService.list("  sea breeze \t", PageRequest.of(2, 5, Sort.by("name")));

		ArgumentCaptor<Pageable> request = ArgumentCaptor.forClass(Pageable.class);
		verify(boatRepository).findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCase(eq("sea breeze"),
				eq("sea breeze"), request.capture());
		assertThat(request.getValue())
				.isEqualTo(PageRequest.of(2, 5, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
		verify(boatRepository, never()).findAll(any(Pageable.class));
	}

	@Test
	void listMapsEntitiesToResponses() {
		Instant createdAt = Instant.parse("2026-12-04T10:15:30.123456Z");
		Boat boat = new Boat("Sea Breeze", "A small sailing boat", createdAt);
		ReflectionTestUtils.setField(boat, "id", 7L);
		Pageable pageable = PageRequest.of(0, 10);
		when(boatRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(boat), pageable, 1));

		Page<BoatResponse> page = boatService.list(null, pageable);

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

	@Test
	void createTrimsTheFieldsAndSetsTheCreationDateFromTheClock() {
		when(boatRepository.save(any(Boat.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 7L));

		BoatResponse created = boatService.create(new BoatRequest("  Sea Breeze ", "\tA small sailing boat \n"));

		Instant truncatedToMicros = Instant.parse("2026-12-05T09:30:15.123456Z");
		assertThat(created).isEqualTo(new BoatResponse(7L, "Sea Breeze", "A small sailing boat", truncatedToMicros));
		ArgumentCaptor<Boat> saved = ArgumentCaptor.forClass(Boat.class);
		verify(boatRepository).save(saved.capture());
		assertThat(saved.getValue().getName()).isEqualTo("Sea Breeze");
		assertThat(saved.getValue().getDescription()).isEqualTo("A small sailing boat");
		assertThat(saved.getValue().getCreatedAt()).isEqualTo(truncatedToMicros);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "   ", "\t\n" })
	void createStoresAnEmptyOrBlankDescriptionAsNull(String description) {
		when(boatRepository.save(any(Boat.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 7L));

		boatService.create(new BoatRequest("Sea Breeze", description));

		ArgumentCaptor<Boat> saved = ArgumentCaptor.forClass(Boat.class);
		verify(boatRepository).save(saved.capture());
		assertThat(saved.getValue().getDescription()).isNull();
	}

	@Test
	void updateReplacesNameAndDescriptionButKeepsIdAndCreationDate() {
		Instant createdAt = Instant.parse("2026-12-04T10:15:30.123456Z");
		Boat boat = withId(new Boat("Old name", "Old description", createdAt), 7L);
		when(boatRepository.findById(7L)).thenReturn(Optional.of(boat));

		BoatResponse updated = boatService.update(7L, new BoatRequest("  New name ", "   "));

		assertThat(updated).isEqualTo(new BoatResponse(7L, "New name", null, createdAt));
		assertThat(boat.getName()).isEqualTo("New name");
		assertThat(boat.getDescription()).isNull();
		assertThat(boat.getCreatedAt()).isEqualTo(createdAt);
	}

	@Test
	void updateOfAnUnknownIdThrowsBoatNotFound() {
		when(boatRepository.findById(42L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> boatService.update(42L, new BoatRequest("New name", null)))
				.isInstanceOf(BoatNotFoundException.class);
	}

	@Test
	void deleteRemovesTheBoat() {
		Boat boat = withId(new Boat("Sea Breeze", null, Instant.parse("2026-12-04T10:15:30.123456Z")), 7L);
		when(boatRepository.findById(7L)).thenReturn(Optional.of(boat));

		boatService.delete(7L);

		verify(boatRepository).delete(boat);
	}

	@Test
	void deleteOfAnUnknownIdThrowsBoatNotFoundAndDeletesNothing() {
		when(boatRepository.findById(42L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> boatService.delete(42L)).isInstanceOf(BoatNotFoundException.class);
		verify(boatRepository, never()).delete(any());
	}

	/** Plays the database's part: gives the saved boat its generated id. */
	private static Boat withId(Boat boat, long id) {
		ReflectionTestUtils.setField(boat, "id", id);
		return boat;
	}

}
