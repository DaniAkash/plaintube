function isDesktop(): boolean {
  const mouse = matchMedia('(hover: hover) and (pointer: fine)').matches;
  return mouse && !/Android/i.test(navigator.userAgent);
}

/** Phones, modified clicks and pages without JavaScript keep the plain download link. */
export function setUpDownloadPopup(): void {
  const button = document.querySelector<HTMLAnchorElement>('#get');
  const box = document.querySelector<HTMLDialogElement>('#get-box');
  if (!button || !box) return;

  button.addEventListener('click', (event) => {
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || !isDesktop()) return;
    event.preventDefault();
    box.showModal();
  });
  box.addEventListener('click', (event) => {
    if (event.target === box) box.close();
  });
  for (const closer of box.querySelectorAll('#get-x, #get-how')) {
    closer.addEventListener('click', () => box.close());
  }
}
