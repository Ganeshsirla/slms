import { Link } from 'react-router-dom';
import BookCover from './BookCover.jsx';
import { Badge } from './ui.jsx';
import Icon from './Icon.jsx';

export default function BookCard({ book, score, matchedTerms = [] }) {
  const available = book.availableCopies > 0;
  return (
    <article className="card group flex flex-col overflow-hidden transition hover:-translate-y-0.5 hover:shadow-xl">
      <Link to={`/books/${book.id}`} className="block" aria-label={`Open ${book.title}`}>
        <BookCover title={book.title} coverUrl={book.coverUrl} className="h-44 w-full" />
      </Link>
      <div className="flex flex-1 flex-col p-4">
        <div className="flex items-center justify-between gap-2">
          <span className="text-[11px] font-semibold uppercase tracking-wider text-brand-600">
            {book.categoryName || 'Catalogue'}
          </span>
          <Badge tone={available ? 'success' : 'warning'}>
            {available ? `${book.availableCopies} available` : 'All on loan'}
          </Badge>
        </div>
        <h3 className="mt-2 line-clamp-2 text-base font-semibold leading-snug text-ink-900">
          <Link to={`/books/${book.id}`} className="hover:text-brand-700">
            {book.title}
          </Link>
        </h3>
        <p className="mt-1 line-clamp-1 text-sm text-ink-500">{book.authors}</p>
        <div className="mt-3 flex items-center gap-2 text-xs text-ink-500">
          <span className="inline-flex items-center gap-1 text-amber-600">
            <Icon name="star" className="h-3.5 w-3.5" />
            <span className="font-semibold text-ink-700">{book.avgRating ? book.avgRating.toFixed(1) : 'New'}</span>
          </span>
          <span aria-hidden="true">·</span>
          <span>{book.ratingCount} review{book.ratingCount === 1 ? '' : 's'}</span>
          {book.publishYear && (
            <>
              <span aria-hidden="true">·</span>
              <span>{book.publishYear}</span>
            </>
          )}
        </div>
        {score > 0 && (
          <div className="mt-3 rounded-lg bg-brand-50/70 px-2.5 py-1.5 text-[11px] text-brand-800">
            <span className="font-semibold">Match {(score * 100).toFixed(0)}%</span>
            {matchedTerms.length > 0 && <span className="text-brand-700/80"> · {matchedTerms.join(', ')}</span>}
          </div>
        )}
        <div className="mt-auto pt-3">
          <Link to={`/books/${book.id}`} className="btn-secondary btn-sm w-full">
            View details
          </Link>
        </div>
      </div>
    </article>
  );
}
