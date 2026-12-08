import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recommendationsApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import BookCover from '../../components/BookCover.jsx';
import { Badge, EmptyState, ErrorState, PageHeader, Skeleton } from '../../components/ui.jsx';
import { money } from '../../utils/format.js';

export default function Recommendations() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    recommendationsApi
      .mine()
      .then(({ data: result }) => active && setData(result))
      .catch((err) => active && setError(errorMessage(err)))
      .finally(() => active && setLoading(false));
    return () => {
      active = false;
    };
  }, []);

  return (
    <div>
      <PageHeader
        eyebrow="For you"
        title="Recommended next reads"
        description="A hybrid of content similarity and co-borrowing, limited to five titles you have not borrowed yet."
      />

      {error && <ErrorState message={error} />}

      {loading && (
        <div className="space-y-4">
          {Array.from({ length: 3 }).map((_, index) => (
            <Skeleton key={index} className="h-32" />
          ))}
        </div>
      )}

      {!loading && data && (
        <>
          <div className="mb-6 flex flex-wrap items-center gap-2">
            <Badge tone="info">{data.strategy}</Badge>
            <span className="text-sm text-ink-500">{data.note}</span>
          </div>

          {data.items.length === 0 ? (
            <EmptyState
              icon="✦"
              title="No suggestions yet"
              description="Borrow and return a couple of titles first — or browse the catalogue while the model learns your taste."
              action={
                <Link to="/" className="btn-primary">
                  Browse catalogue
                </Link>
              }
            />
          ) : (
            <ul className="space-y-4">
              {data.items.map((item) => (
                <li key={item.bookId} className="card flex flex-col gap-4 p-4 sm:flex-row">
                  <Link to={`/books/${item.bookId}`} className="w-full shrink-0 sm:w-28" aria-label={item.title}>
                    <BookCover
                      title={item.title}
                      coverUrl={item.coverUrl}
                      compact
                      className="h-36 w-full rounded-xl sm:h-28"
                    />
                  </Link>
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <Link
                        to={`/books/${item.bookId}`}
                        className="text-lg font-semibold text-ink-900 hover:text-brand-700"
                      >
                        {item.title}
                      </Link>
                      <Badge tone={item.availableCopies > 0 ? 'success' : 'warning'}>
                        {item.availableCopies > 0 ? `${item.availableCopies} available` : 'Waitlist'}
                      </Badge>
                    </div>
                    <p className="text-sm text-ink-500">{item.authors}</p>
                    <p className="mt-2 text-sm text-ink-700">{item.reason}</p>
                    <div className="mt-3 flex flex-wrap items-center gap-4 text-xs text-ink-500">
                      <span className="inline-flex items-center gap-1">
                        <span className="font-semibold text-ink-700">Content</span>
                        <span className="h-1.5 w-20 overflow-hidden rounded-full bg-ink-100">
                          <span
                            className="block h-full rounded-full bg-brand-500"
                            style={{ width: `${Math.min(100, item.contentScore * 250)}%` }}
                          />
                        </span>
                        {item.contentScore.toFixed(2)}
                      </span>
                      <span className="inline-flex items-center gap-1">
                        <span className="font-semibold text-ink-700">Co-borrow</span>
                        <span className="h-1.5 w-20 overflow-hidden rounded-full bg-ink-100">
                          <span
                            className="block h-full rounded-full bg-emerald-500"
                            style={{ width: `${Math.min(100, item.collaborativeScore * 100)}%` }}
                          />
                        </span>
                        {item.collaborativeScore.toFixed(2)}
                      </span>
                      <span>Rating {item.avgRating.toFixed(1)}</span>
                      <span>Total score {item.score.toFixed(3)}</span>
                    </div>
                  </div>
                  <div className="flex items-center sm:flex-col sm:justify-center">
                    <Link to={`/books/${item.bookId}`} className="btn-primary btn-sm">
                      View book
                    </Link>
                  </div>
                </li>
              ))}
            </ul>
          )}

          <div className="card mt-8 p-5 text-sm text-ink-600">
            <h2 className="text-base font-semibold text-ink-900">How this works</h2>
            <p className="mt-2">
              Each title becomes a TF-IDF vector over its title, authors, category, description and tags. The content
              score is the mean cosine similarity to what you have borrowed. The co-borrow score counts other members
              who borrowed your titles and then this one. Final score = 0.65 × content + 0.35 × co-borrowing.
            </p>
            <p className="mt-2 text-xs text-ink-500">
              New members with no history get popular titles instead — a documented cold-start fallback rather than a
              pretend personalisation. {money(0).slice(0, 0)}
            </p>
          </div>
        </>
      )}
    </div>
  );
}
