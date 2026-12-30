import components from 'fumadocs-ui/mdx';
import { DocsBody } from 'fumadocs-ui/layouts/docs/page';
import type { MDXComponents } from 'mdx/types';
import { TranslationProvider } from '@fuma-translate/react';
import { useRef, useState, type ReactNode } from 'react';
import { chinese } from '../lib/chinese';

// 正文和导航由两个独立的 React 组件渲染。
function Article({ lang, children }: { lang?: string; children?: ReactNode }) {
  return (
    <TranslationProvider translations={lang === 'zh' ? chinese : {}}>
      <DocsBody>{children}</DocsBody>
    </TranslationProvider>
  );
}

function Screen({ caption, children, en = false }: {
  caption: string; children?: ReactNode; en?: boolean;
}) {
  const figure = useRef<HTMLElement>(null);
  const dialog = useRef<HTMLDialogElement>(null);
  const [full, setFull] = useState<string>();
  function expand() {
    const source = figure.current!.querySelector<HTMLImageElement>('.capture img')!;
    setFull(source.currentSrc || source.src);
    dialog.current!.showModal();
  }
  return (
    <figure className="guide-photo not-prose" ref={figure}>
      <div className="capture">
        {children}
        <button type="button" onClick={expand} aria-haspopup="dialog"
          aria-label={en ? `Enlarge ${caption}` : `放大${caption}`} />
      </div>
      <figcaption>{caption}</figcaption>
      <dialog ref={dialog} aria-label={caption} onClick={event=>{
        if(event.target === dialog.current) dialog.current.close();
      }}>
        <form method="dialog">
          <button aria-label={en?'Close image':'关闭大图'}>
            {full && <img src={full} alt={caption}/>}
          </button>
        </form>
      </dialog>
    </figure>
  );
}

export default { ...components, wrapper: Article, Screen } satisfies MDXComponents;
