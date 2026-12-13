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

// Picked once per run, so two runs never book the same slot. Deriving it from
// the clock was not enough: two runs in the same minute produced the same slot
// and the second one failed against the bookings the first had left behind.
const runOffsetMinutes = Math.floor(Math.random() * 500_000);

// A slot this run owns. The same offset always gives the same slot, which is
// what lets the double booking test ask for one slot twice on purpose.
export function freeSlot(offsetMinutes = 0): string {
  const when = new Date();
  when.setHours(8, 0, 0, 0);
  when.setMinutes(when.getMinutes() + runOffsetMinutes + offsetMinutes);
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
