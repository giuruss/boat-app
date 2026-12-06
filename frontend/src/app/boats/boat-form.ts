import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { BoatApi, FieldError } from './boat-api';

/** The limits of the backend (decision record 0007), checked in the browser too. */
const NAME_MAX_LENGTH = 100;
const DESCRIPTION_MAX_LENGTH = 1000;

type FieldName = 'name' | 'description';

/**
 * The boat form, at `/boats/new` (decision record 0012). The same component will also edit a boat.
 * <p>
 * The browser checks the backend's rules, with the backend's messages, so that the user sees them
 * at once. The backend stays the reference: its 400 answer lists each invalid field with its message,
 * shown under that field.
 */
@Component({
  selector: 'app-boat-form',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './boat-form.html',
  styleUrl: './boat-form.css',
})
export class BoatForm {
  private readonly boatApi = inject(BoatApi);
  private readonly router = inject(Router);

  protected readonly nameMaxLength = NAME_MAX_LENGTH;
  protected readonly descriptionMaxLength = DESCRIPTION_MAX_LENGTH;

  /** The two fields and their rules, as typed Reactive Forms: the values are always strings. */
  protected readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [notBlank, Validators.maxLength(NAME_MAX_LENGTH)],
    }),
    description: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(DESCRIPTION_MAX_LENGTH)],
    }),
  });

  /** True while the save request runs, so that it cannot be sent twice. */
  protected readonly saving = signal(false);
  /** True once the user has tried to save: every field's message is then shown. */
  protected readonly submitted = signal(false);
  /** An error that belongs to no field, shown above the form. */
  protected readonly formError = signal<string | null>(null);

  protected save(): void {
    this.submitted.set(true);
    this.formError.set(null);
    if (this.form.invalid || this.saving()) {
      return;
    }
    this.saving.set(true);
    this.boatApi.create(this.form.getRawValue()).subscribe({
      // The new boat's page replaces the form in the history: Back then leads to the list, not to an
      // empty form.
      next: (boat) => this.router.navigate(['/boats', boat.id], { replaceUrl: true }),
      error: (error: unknown) => {
        this.showErrors(error);
        this.saving.set(false);
      },
    });
  }

  /**
   * The message under a field, or null. Shown once the user has left the field or tried to save, not
   * while typing for the first time.
   */
  protected errorOf(field: FieldName): string | null {
    const control = this.form.controls[field];
    if (!control.errors || !(control.touched || this.submitted())) {
      return null;
    }
    if (control.errors['server']) {
      return control.errors['server'];
    }
    const label = field === 'name' ? 'Name' : 'Description';
    if (control.errors['required']) {
      return `${label} is required.`;
    }
    if (control.errors['maxlength']) {
      return `${label} must be at most ${control.errors['maxlength'].requiredLength} characters.`;
    }
    return null;
  }

  /**
   * A 400 answer lists the invalid fields: each message goes under its field, and disappears when the
   * user changes the field. Any other error, or a field the form does not have, is shown above the form.
   * The values typed are kept.
   */
  private showErrors(error: unknown): void {
    if (!(error instanceof HttpErrorResponse) || error.status !== 400) {
      this.formError.set('The boat could not be saved. Please try again later.');
      return;
    }
    const fieldErrors: FieldError[] = error.error?.errors ?? [];
    let shownUnderAField = fieldErrors.length > 0;
    for (const { field, message } of fieldErrors) {
      if (field === 'name' || field === 'description') {
        this.form.controls[field].setErrors({ server: message });
      } else {
        shownUnderAField = false;
      }
    }
    if (!shownUnderAField) {
      this.formError.set('The boat could not be saved. Please check the values and try again.');
    }
  }
}

/** Like Validators.required, but a value made only of spaces is missing too, as in the backend. */
function notBlank(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim() === '' ? { required: true } : null;
}
