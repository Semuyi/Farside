import { useStaticSearch } from 'fumadocs-core/search/client';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import type { SharedProps } from 'fumadocs-ui/contexts/search';
import {
  SearchDialog, SearchDialogOverlay, SearchDialogContent, SearchDialogHeader, SearchDialogIcon,
  SearchDialogInput, SearchDialogClose, SearchDialogList,
} from 'fumadocs-ui/components/dialog/search';

export default function Search(props: SharedProps) {
  const { locale } = useI18n();
  const search = useStaticSearch({ from: import.meta.env.BASE_URL + 'search.json', locale });
  return (
    <SearchDialog {...props} {...search}>
      <SearchDialogOverlay/>
      <SearchDialogContent className="guide-search">
        <SearchDialogHeader>
          <SearchDialogIcon/>
          <SearchDialogInput/>
          <SearchDialogClose/>
        </SearchDialogHeader>
        <SearchDialogList/>
      </SearchDialogContent>
    </SearchDialog>
  );
}
