import { expect, test } from '@playwright/test';
import { choose, freeSlot, signIn, signOut } from './helpers';

test('a doctor writes up a visit and exports their records as CSV', async ({ page }) => {
  const slot = freeSlot(240);
  const diagnosis = 'Angina, stable';

  await signIn(page, 'receptionist');
  await page.goto('/appointments/new');
  await choose(page, '#patientId', 'Tomislav Babić');
  await choose(page, '#doctorId', 'Ivan Horvat');
  await page.fill('#scheduledAt', slot);
  await page.fill('#reason', 'Follow-up for the export test');
  await page.getByRole('button', { name: 'Book', exact: true }).click();
  await expect(page).toHaveURL(/\/appointments$/);

  await signOut(page);
  await signIn(page, 'doctor');

  await page.goto('/records/new');
  await choose(page, '#appointmentId', 'Tomislav Babić');
  await page.fill('#visitDate', new Date().toISOString().slice(0, 10));
  await page.fill('#diagnosis', diagnosis);
  // A comma and a quotation mark, so the CSV has to escape them properly.
  await page.fill('#notes', 'Patient said "it comes and goes", review in 3 months');
  await page.getByRole('button', { name: 'Save', exact: true }).click();
  await expect(page).toHaveURL(/\/records$/);

  const download = await Promise.all([
    page.waitForEvent('download'),
    page.getByRole('link', { name: 'Export CSV' }).click(),
  ]).then(([d]) => d);

  expect(download.suggestedFilename()).toBe('records-horvat.csv');

  const file = await download.path();
  const csv = require('node:fs').readFileSync(file, 'utf8') as string;

  expect(csv.split('\n')[0].trim())
    .toBe('visit_date,patient,date_of_birth,diagnosis,notes');
  expect(csv).toContain('"Tomislav Babić"');
  expect(csv).toContain(`"${diagnosis}"`);
  expect(csv).toContain('"Patient said ""it comes and goes"", review in 3 months"');
});
