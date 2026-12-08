import { useState } from 'react';
import Icon from './Icon.jsx';

const EXAMPLES = [
  'easy book on operating systems for beginners',
  'sql for data analysis',
  'quantum mechanics primer',
  'something on marketing strategy',
];

export default function SearchBar({ value = '', onSearch, large = false }) {
  const [query, setQuery] = useState(value);

  const submit = (event) => {
    event.preventDefault();
    onSearch(query.trim());
  };

  return (
    <div className="w-full">
      <form onSubmit={submit} role="search" className="relative">
        <label htmlFor="smart-search" className="sr-only">
          Search the catalogue by what you mean
        </label>
        <span className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-ink-400">
          <Icon name="search" className={large ? 'h-5 w-5' : 'h-4 w-4'} />
        </span>
        <input
          id="smart-search"
          type="search"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder="Describe what you need, e.g. an easy book on operating systems"
          className={`w-full rounded-2xl border border-ink-200 bg-white pl-11 pr-28 text-ink-900 placeholder:text-ink-400 focus:border-brand-400 focus:outline-none focus:ring-4 focus:ring-brand-100 ${
            large ? 'py-4 text-base shadow-card' : 'py-3 text-sm'
          }`}
          autoComplete="off"
        />
        <button
          type="submit"
          className={`absolute right-2 top-1/2 -translate-y-1/2 ${
            large ? 'btn-primary' : 'btn-primary btn-sm'
          }`}
        >
          Search
        </button>
      </form>
      {large && (
        <div className="mt-3 flex flex-wrap items-center gap-2 text-xs text-brand-100">
          <span className="font-medium">Try:</span>
          {EXAMPLES.map((example) => (
            <button
              key={example}
              type="button"
              onClick={() => {
                setQuery(example);
                onSearch(example);
              }}
              className="rounded-full border border-white/30 bg-white/95 px-3 py-1 text-ink-700 transition hover:border-white hover:bg-white hover:text-brand-800"
            >
              {example}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
