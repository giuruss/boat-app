import { TestBed } from '@angular/core/testing';
import { Confirmation } from './confirmation';

describe('Confirmation', () => {
  afterEach(() => vi.restoreAllMocks());

  it.each([true, false])("asks the browser's dialog, and returns its answer: %s", (answer) => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(answer);

    const confirmed = TestBed.inject(Confirmation).ask('Delete the boat?');

    expect(confirm).toHaveBeenCalledWith('Delete the boat?');
    expect(confirmed).toBe(answer);
  });
});
