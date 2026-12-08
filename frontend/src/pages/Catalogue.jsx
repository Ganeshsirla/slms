import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { booksApi } from '../api/index.js';
import { errorMessage } from '../api/client.js';
import BookCard from '../components/BookCard.jsx';
import SearchBar from '../components/SearchBar.jsx';
import Icon from '../components/Icon.jsx';
import { EmptyState, ErrorState, Pagination, Skeleton } from '../components/ui.jsx';
import { useAuth } from '../auth/AuthContext.jsx';

const SORTS = [
  { value: 'title', label: 'Title A–Z' },
  { value: 'rating', label: 'Highest rated' },
  { value: 'newest', label: 'Recently added' },
  { value: 'year', label: 'Newest published' },
];

export default function Catalogue() {
  const { isStaff } = useAuth();
  const [query, setQuery] = useState('');
  const [filters, setFilters] = useState({ categoryId: '', availableOnly: false, sort: 'title' });
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    booksApi
      .categories()
      .then(({ data: list }) => setCategories(list))
      .catch(() => setCategories([]));
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data: result } = await booksApi.list({
        q: query || undefined,
        categoryId: filters.categoryId || undefined,
        availableOnly: filters.availableOnly || undefined,
        sort: filters.sort,
        page,
        size: 12,
      });
      setData(result);
    } catch (err) {
      setError(errorMessage(err, 'Could not load the catalogue.'));
    } finally {
      setLoading(false);
    }
  }, [query, filters, page]);

  useEffect(() => {
    load();
  }, [load]);

  const onSearch = (value) => {
    setQuery(value);
    setPage(0);
  };

  const updateFilter = (patch) => {
    setFilters((current) => ({ ...current, ...patch }));
    setPage(0);
  };

  const activeFilters = Boolean(filters.categoryId || filters.availableOnly);
  const hits = data?.hits || [];

  return (
    <div>
      <section className="relative overflow-hidden border-b border-ink-100 bg-gradient-to-b from-brand-900 via-brand-800 to-brand-700 text-white">
        <div
          className="pointer-events-none absolute inset-0 opacity-20"
          style={{
            backgroundImage:
              'radial-gradient(circle at 20% 20%, #ffffff 0, transparent 35%), radial-gradient(circle at 80% 0%, #a5b4fc 0, transparent 40%)',
          }}
          aria-hidden="true"
        />
        <div className="relative mx-auto w-full max-w-6xl px-4 py-14 sm:px-6 sm:py-20">
          <p className="mb-3 text-xs font-semibold uppercase tracking-[0.22em] text-brand-200">
            Campus library · smart search
          </p>
          <h1 className="max-w-3xl font-display text-4xl font-semibold leading-tight sm:text-5xl">
            Find the book you <em className="text-brand-200">mean</em>, not just the title you know.
          </h1>
          <p className="mt-4 max-w-2xl text-sm text-brand-100 sm:text-base">
            Type what you actually need. The catalogue understands synonyms, forgives typos, and ranks results by
            relevance, availability and how students rated them.
          </p>
          <div className="mt-8 max-w-3xl">
            <SearchBar large onSearch={onSearch} value={query} />
          </div>
          <div className="mt-8 flex flex-wrap gap-4 text-xs text-brand-100">
            <span className="inline-flex items-center gap-2">
              <Icon name="sparkle" className="h-4 w-4 text-brand-200" /> TF-IDF + synonym ranking
            </span>
            <span className="inline-flex items-center gap-2">
              <Icon name="book" className="h-4 w-4 text-brand-200" /> Live copy availability
            </span>
            <span className="inline-flex items-center gap-2">
              <Icon name="users" className="h-4 w-4 text-brand-200" /> Reviews from real borrowers
            </span>
            {isStaff && (
              <Link to="/staff" className="inline-flex items-center gap-1 font-semibold text-white underline-offset-4 hover:underline">
                Open staff console <Icon name="arrow" className="h-4 w-4" />
              </Link>
            )}
          </div>
        </div>
      </section>

      <section className="mx-auto w-full max-w-6xl px-4 py-10 sm:px-6">
        <div className="card mb-8 flex flex-col gap-4 p-4 sm:flex-row sm:items-end">
          <div className="sm:w-64">
            <label className="label" htmlFor="filter-category">
              Category
            </label>
            <select
              id="filter-category"
              className="input"
              value={filters.categoryId}
              onChange={(event) => updateFilter({ categoryId: event.target.value })}
            >
              <option value="">All categories</option>
              {categories.map((category) => (
                <option key={category.id} value={category.id}>
                  {category.name} ({category.bookCount})
                </option>
              ))}
            </select>
          </div>
          <div className="sm:w-52">
            <label className="label" htmlFor="filter-sort">
              Sort by
            </label>
            <select
              id="filter-sort"
              className="input"
              value={filters.sort}
              onChange={(event) => updateFilter({ sort: event.target.value })}
            >
              {SORTS.map((sort) => (
                <option key={sort.value} value={sort.value}>
                  {sort.label}
                </option>
              ))}
            </select>
          </div>
          <label className="flex items-center gap-2 pb-2.5 text-sm font-medium text-ink-700">
            <input
              type="checkbox"
              className="h-4 w-4 rounded border-ink-300 text-brand-700 focus:ring-brand-300"
              checked={filters.availableOnly}
              onChange={(event) => updateFilter({ availableOnly: event.target.checked })}
            />
            Available now only
          </label>
          {activeFilters && (
            <button
              type="button"
              className="btn-ghost btn-sm mb-1"
              onClick={() => updateFilter({ categoryId: '', availableOnly: false })}
            >
              Clear filters
            </button>
          )}
        </div>

        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-xl font-semibold text-ink-900">
              {query ? `Results for “${query}”` : 'Browse the catalogue'}
            </h2>
            {data && (
              <p className="mt-1 text-sm text-ink-500">
                {data.total} title{data.total === 1 ? '' : 's'} found
                {data.expandedTerms?.length > 0 && (
                  <span className="text-ink-400"> · also matched: {data.expandedTerms.slice(0, 6).join(', ')}</span>
                )}
              </p>
            )}
          </div>
          {query && (
            <button type="button" className="btn-ghost btn-sm" onClick={() => onSearch('')}>
              Clear search
            </button>
          )}
        </div>

        {error && <ErrorState message={error} onRetry={load} />}

        {loading && (
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
            {Array.from({ length: 8 }).map((_, index) => (
              <div key={index} className="card overflow-hidden p-0">
                <Skeleton className="h-44 w-full rounded-none" />
                <div className="space-y-3 p-4">
                  <Skeleton className="h-3 w-20" />
                  <Skeleton className="h-4 w-full" />
                  <Skeleton className="h-3 w-2/3" />
                  <Skeleton className="h-8 w-full" />
                </div>
              </div>
            ))}
          </div>
        )}

        {!loading && !error && hits.length === 0 && (
          <EmptyState
            icon="⌕"
            title="No titles matched that"
            description={
              query
                ? 'Try fewer words, a different phrasing, or clear the filters. The search also understands common synonyms like “OS” and “operating systems”.'
                : 'The catalogue is empty. A librarian can add titles from the staff console.'
            }
            action={
              (query || activeFilters) && (
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={() => {
                    onSearch('');
                    updateFilter({ categoryId: '', availableOnly: false });
                  }}
                >
                  Reset search
                </button>
              )
            }
          />
        )}

        {!loading && !error && hits.length > 0 && (
          <>
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
              {hits.map((hit) => (
                <BookCard key={hit.book.id} book={hit.book} score={hit.score} matchedTerms={hit.matchedTerms} />
              ))}
            </div>
            <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
          </>
        )}
      </section>
    </div>
  );
}
