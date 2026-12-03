const SETTLE_MS = 160;

export function setUpPhoneStrip(): void {
  const strip = document.querySelector<HTMLElement>('#strip');
  const buttons = document.querySelectorAll<HTMLButtonElement>('[data-go]');
  if (!strip) return;

  const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');
  // Where the running movement will end. Clicks during it count from here, so none is lost.
  let target: number | undefined;
  let settle: ReturnType<typeof setTimeout> | undefined;

  const end = () => strip.scrollWidth - strip.clientWidth;
  const position = () => target ?? strip.scrollLeft;

  const step = () => {
    const [first, second] = strip.querySelectorAll('figure');
    return first && second ? second.offsetLeft - first.offsetLeft : strip.clientWidth;
  };

  const markEnds = () => {
    for (const button of buttons) {
      const atEnd = Number(button.dataset['go']) < 0 ? position() <= 1 : position() >= end() - 1;
      // Not the disabled attribute, which would drop the keyboard focus at the last phone.
      button.setAttribute('aria-disabled', String(atEnd));
    }
  };

  const move = (direction: number) => {
    const phones = position() / step();
    // The margin absorbs rounding. Between two phones, go to the next whole one.
    const from = direction > 0 ? Math.floor(phones + 0.05) : Math.ceil(phones - 0.05);
    target = Math.max(0, Math.min(end(), (from + direction) * step()));
    strip.scrollTo({ left: target, behavior: reducedMotion.matches ? 'instant' : 'smooth' });
    markEnds();
  };

  for (const button of buttons) {
    button.addEventListener('click', () => {
      if (button.getAttribute('aria-disabled') !== 'true') move(Number(button.dataset['go']));
    });
  }
  strip.addEventListener(
    'scroll',
    () => {
      clearTimeout(settle);
      settle = setTimeout(() => {
        target = undefined;
        markEnds();
      }, SETTLE_MS);
    },
    { passive: true },
  );
  addEventListener('resize', () => {
    target = undefined;
    markEnds();
  });
  markEnds();
}
