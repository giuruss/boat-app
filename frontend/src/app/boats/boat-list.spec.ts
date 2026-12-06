import { Location } from '@angular/common';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Subject, of, throwError } from 'rxjs';
import { Boat, BoatApi, BoatPage } from './boat-api';
import { BoatList } from './boat-list';

/** Stands for the boat's page, which these tests do not need. */
@Component({ template: '' })
class BoatPageStub {}

describe('BoatList', () => {
  let boatApi: { list: ReturnType<typeof vi.fn> };
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    boatApi = { list: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'boats', component: BoatList },
          { path: 'boats/:id', component: BoatPageStub },
        ]),
        { provide: BoatApi, useValue: boatApi },
      ],
    });
    harness = await RouterTestingHarness.create();
  });

  async function open(url: string): Promise<void> {
    await harness.navigateByUrl(url, BoatList);
    await harness.fixture.whenStable();
  }

  function element(): HTMLElement {
    return harness.routeNativeElement as HTMLElement;
  }

  function text(): string {
    return element().textContent ?? '';
  }

  function link(label: string): HTMLAnchorElement | undefined {
    return Array.from(element().querySelectorAll('a')).find(
      (candidate) => candidate.textContent?.trim() === label,
    );
  }

  function boat(id: number, name: string, description: string | null = null): Boat {
    return { id, name, description, createdAt: '2026-12-05T10:00:00Z' };
  }

  /** A page of the API, with the page number counted from 0. */
  function page(content: Boat[], number: number, totalElements: number): BoatPage {
    return {
      content,
      page: { size: 10, number, totalElements, totalPages: Math.ceil(totalElements / 10) },
    };
  }

  it('shows a loading state, then the boats of the first page', async () => {
    const answer = new Subject<BoatPage>();
    boatApi.list.mockReturnValue(answer);

    await open('/boats');
    expect(text()).toContain('Loading…');

    answer.next(page([boat(2, 'Sea Breeze', 'A fast sloop'), boat(1, 'Blue Whale')], 0, 2));
    await harness.fixture.whenStable();

    expect(boatApi.list).toHaveBeenCalledWith(0);
    expect(text()).not.toContain('Loading…');
    const names = Array.from(element().querySelectorAll('.boat .name')).map((name) =>
      name.textContent?.trim(),
    );
    expect(names).toEqual(['Sea Breeze', 'Blue Whale']);
    expect(text()).toContain('A fast sloop');
  });

  it('reads the page number from the URL, counted from 1, and asks the API for it counted from 0', async () => {
    boatApi.list.mockReturnValue(of(page([boat(1, 'Blue Whale')], 1, 11)));

    await open('/boats?page=2');

    expect(boatApi.list).toHaveBeenCalledWith(1);
    expect(text()).toContain('Page 2 of 2');
  });

  it.each(['abc', '0', '-1', '2.5'])('shows the first page when the page number is %s', async (value) => {
    boatApi.list.mockReturnValue(of(page([boat(1, 'Blue Whale')], 0, 1)));

    await open(`/boats?page=${value}`);

    expect(boatApi.list).toHaveBeenCalledWith(0);
  });

  it('links to the previous and next pages, the first one without a page number', async () => {
    boatApi.list.mockReturnValue(of(page([boat(11, 'Sea Breeze')], 1, 25)));

    await open('/boats?page=2');

    expect(text()).toContain('Page 2 of 3');
    expect(link('Previous')?.getAttribute('href')).toBe('/boats');
    expect(link('Next')?.getAttribute('href')).toBe('/boats?page=3');
  });

  it('has no previous link on the first page and no next link on the last one', async () => {
    boatApi.list.mockReturnValueOnce(of(page([boat(2, 'Sea Breeze')], 0, 11)));
    await open('/boats');
    expect(link('Previous')).toBeUndefined();
    expect(link('Next')).toBeDefined();

    boatApi.list.mockReturnValueOnce(of(page([boat(1, 'Blue Whale')], 1, 11)));
    await open('/boats?page=2');
    expect(link('Previous')).toBeDefined();
    expect(link('Next')).toBeUndefined();
  });

  it("links each boat to its page, which receives the list's page number", async () => {
    boatApi.list.mockReturnValue(of(page([boat(12, 'Sea Breeze')], 1, 11)));
    await open('/boats?page=2');

    const boatLink = element().querySelector('a.boat') as HTMLAnchorElement;
    expect(boatLink.getAttribute('href')).toBe('/boats/12');

    boatLink.click();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/boats/12');
    expect(TestBed.inject(Location).getState()).toMatchObject({ listPage: 2 });
  });

  it('offers to add a boat, even when the fleet is empty', async () => {
    boatApi.list.mockReturnValue(of(page([], 0, 0)));

    await open('/boats');

    expect(link('Add a boat')?.getAttribute('href')).toBe('/boats/new');
  });

  it('shows no page links when all the boats fit on one page', async () => {
    boatApi.list.mockReturnValue(of(page([boat(1, 'Blue Whale')], 0, 1)));

    await open('/boats');

    expect(element().querySelector('nav')).toBeNull();
  });

  it('loads the new page when the page number in the URL changes', async () => {
    boatApi.list.mockReturnValueOnce(of(page([boat(2, 'Sea Breeze')], 0, 11)));
    await open('/boats');

    boatApi.list.mockReturnValueOnce(of(page([boat(1, 'Blue Whale')], 1, 11)));
    await open('/boats?page=2');

    expect(boatApi.list).toHaveBeenLastCalledWith(1);
    expect(text()).toContain('Blue Whale');
    expect(text()).not.toContain('Sea Breeze');
  });

  it('shows that the fleet is empty', async () => {
    boatApi.list.mockReturnValue(of(page([], 0, 0)));

    await open('/boats');

    expect(text()).toContain('No boats yet.');
  });

  it('offers the first page when the page is past the last one', async () => {
    boatApi.list.mockReturnValue(of(page([], 6, 25)));

    await open('/boats?page=7');

    expect(text()).toContain('This page is empty.');
    expect(link('Go to the first page')?.getAttribute('href')).toBe('/boats');
  });

  it('shows an error when the boats cannot be loaded, and loads them again on request', async () => {
    boatApi.list.mockReturnValueOnce(throwError(() => new Error('down')));
    await open('/boats?page=2');

    expect(text()).toContain('The boats could not be loaded. Please try again later.');

    boatApi.list.mockReturnValueOnce(of(page([boat(1, 'Blue Whale')], 1, 11)));
    (element().querySelector('.alert button') as HTMLButtonElement).click();
    await harness.fixture.whenStable();

    expect(boatApi.list).toHaveBeenCalledTimes(2);
    expect(boatApi.list).toHaveBeenLastCalledWith(1);
    expect(text()).toContain('Blue Whale');
    expect(text()).not.toContain('could not be loaded');
  });
});
