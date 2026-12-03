export function setUpDemoQueue(): void {
  const queue = document.querySelector('#queue');
  if (!queue) return;

  for (const button of document.querySelectorAll<HTMLButtonElement>('.add')) {
    let row: HTMLLIElement | undefined;
    button.addEventListener('click', () => {
      if (row) {
        row.remove();
        row = undefined;
      } else {
        const card = button.closest('.vc');
        const thumb = card?.querySelector('.thumb');
        const lines = card?.querySelector('.vt')?.parentElement;
        if (!thumb || !lines) return;
        row = document.createElement('li');
        row.className = 'vrow new';
        row.append(thumb.cloneNode(true), lines.cloneNode(true));
        queue.append(row);
      }
      button.setAttribute('aria-pressed', String(row !== undefined));
    });
  }
}
