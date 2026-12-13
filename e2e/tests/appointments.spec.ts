import { expect, test } from '@playwright/test';
import { choose, freeSlot, signIn } from './helpers';

test.describe('booking an appointment', () => {
  test('a receptionist books a visit', async ({ page }) => {
    const slot = freeSlot();

    await signIn(page, 'receptionist');
    await page.goto('/appointments/new');

    await choose(page, '#patientId', 'Marko Marić');
    await choose(page, '#doctorId', 'Ivan Horvat');
    await page.fill('#scheduledAt', slot);
    await page.fill('#reason', 'Chest pain, booked by a browser test');
    await page.getByRole('button', { name: 'Book', exact: true }).click();

    await expect(page).toHaveURL(/\/appointments$/);
    await expect(page.getByRole('status'))
      .toContainText('Marko Marić is booked in with Dr Ivan Horvat.');
    await expect(page.locator('table.table')).toContainText('Chest pain, booked by a browser test');
  });

  test('the same doctor cannot be booked twice in one slot', async ({ page }) => {
    const slot = freeSlot(120);

    await signIn(page, 'receptionist');

    await page.goto('/appointments/new');
    await choose(page, '#patientId', 'Ivana Jurić');
    await choose(page, '#doctorId', 'Maja Kovač');
    await page.fill('#scheduledAt', slot);
    await page.fill('#reason', 'First booking in this slot');
    await page.getByRole('button', { name: 'Book', exact: true }).click();
    await expect(page).toHaveURL(/\/appointments$/);

    // Same doctor, same minute, a different patient.
    await page.goto('/appointments/new');
    await choose(page, '#patientId', 'Petra Vuković');
    await choose(page, '#doctorId', 'Maja Kovač');
    await page.fill('#scheduledAt', slot);
    await page.fill('#reason', 'Second booking in the same slot');
    await page.getByRole('button', { name: 'Book', exact: true }).click();

    await expect(page.getByRole('alert'))
      .toContainText('Dr Maja Kovač already has an appointment on');
    // The form comes back rather than the list, and nothing was saved.
    await expect(page.locator('#scheduledAt')).toBeVisible();

    await page.goto('/appointments');
    await expect(page.locator('table.table')).toContainText('First booking in this slot');
    await expect(page.locator('table.table'))
      .not.toContainText('Second booking in the same slot');
  });
});
