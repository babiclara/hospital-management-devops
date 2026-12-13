import { expect, Page } from '@playwright/test';

export const accounts = {
  receptionist: { username: 'receptionist', password: 'recep123' },
  doctor: { username: 'dr.horvat', password: 'doctor123' },
  admin: { username: 'admin', password: 'admin123' },
};

export async function signIn(page: Page, who: keyof typeof accounts) {
  const { username, password } = accounts[who];
  await page.goto('/login');
  await page.fill('#username', username);
  await page.fill('#password', password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toContainText('Welcome');
}

// A slot no earlier run has used, so a re-run never clashes with its own history.
export function freeSlot(offsetMinutes = 0): string {
  const when = new Date();
  when.setFullYear(when.getFullYear() + 1);
  when.setSeconds(0, 0);
  when.setMinutes(0);
  const minutesSinceEpoch = Math.floor(Date.now() / 60_000) % 600;
  when.setHours(8, 0);
  when.setMinutes(minutesSinceEpoch + offsetMinutes);
  return toLocalInput(when);
}

function toLocalInput(when: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${when.getFullYear()}-${pad(when.getMonth() + 1)}-${pad(when.getDate())}`
       + `T${pad(when.getHours())}:${pad(when.getMinutes())}`;
}

export async function signOut(page: Page) {
  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page).toHaveURL(/\/login/);
}

// The dropdowns show more than the name — "Ivan Horvat — Cardiology", or an
// appointment with its date in front — so the tests match on a fragment.
export async function choose(page: Page, selector: string, fragment: string) {
  const value = await page.locator(`${selector} option`).evaluateAll(
    (options, wanted) => {
      const match = options.find(o => (o.textContent ?? '').includes(wanted));
      if (!match) {
        const seen = options.map(o => (o.textContent ?? '').trim()).join(' | ');
        throw new Error(`no option containing "${wanted}". Options: ${seen}`);
      }
      return (match as HTMLOptionElement).value;
    },
    fragment,
  );
  await page.selectOption(selector, value);
}
