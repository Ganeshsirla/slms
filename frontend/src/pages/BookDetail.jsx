import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { booksApi, loansApi, qrUrl, reservationsApi } from '../api/index.js';
import { errorMessage } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { useToast } from '../components/Toast.jsx';
import BookCover from '../components/BookCover.jsx';
import Icon from '../components/Icon.jsx';
import { Badge, EmptyState, ErrorState, Field, FullPageLoader, Modal } from '../components/ui.jsx';
import { formatDate, toneFor, titleCase } from '../utils/format.js';

function Stars({ rating }) {
  return (
    <span className="inline-flex items-center gap-0.5 text-amber-500" aria-label={`${rating.toFixed(1)} out of 5`}>
      {[1, 2, 3, 4, 5].map((star) => (
        <span key={star} className={star <= Math.round(rating) ? '' : 'text-ink-200'} aria-hidden="true">
          ★
        </span>
      ))}
    </span>
  );
}

export default function BookDetail() {
  const { id } = useParams();
  const { user, isStaff, isStudent } = useAuth();
  const toast = useToast();
  const [book, setBook] = useState(null);
  const [copies, setCopies] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [queue, setQueue] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedCopy, setSelectedCopy] = useState('');
  const [busy, setBusy] = useState(false);
  const [qrCopy, setQrCopy] = useState(null);
  const [reviewForm, setReviewForm] = useState({ rating: 5, comment: '' });

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [bookResponse, copiesResponse, reviewsResponse] = await Promise.all([
        booksApi.get(id),
        booksApi.copies(id),
        booksApi.reviews(id),
      ]);
      setBook(bookResponse.data);
      setCopies(copiesResponse.data);
      setReviews(reviewsResponse.data);
      const available = copiesResponse.data.filter((copy) => copy.status === 'AVAILABLE');
      setSelectedCopy(available[0]?.id ?? '');
      if (isStaff) {
        const queueResponse = await reservationsApi.queue(id);
        setQueue(queueResponse.data);
      }
    } catch (err) {
      setError(errorMessage(err, 'Could not load this book.'));
    } finally {
      setLoading(false);
    }
  }, [id, isStaff]);

  useEffect(() => {
    load();
  }, [load]);

  const availableCopies = copies.filter((copy) => copy.status === 'AVAILABLE');

  const borrow = async () => {
    if (!selectedCopy) return;
    setBusy(true);
    try {
      await loansApi.issue({ memberId: user.member.id, copyId: Number(selectedCopy) });
      toast.success('Copy issued. Check "My loans" for the due date.');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const reserve = async () => {
    setBusy(true);
    try {
      const { data } = await reservationsApi.create(book.id);
      toast.success(`Added to the waitlist at position ${data.queuePosition}.`);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const submitReview = async (event) => {
    event.preventDefault();
    setBusy(true);
    try {
      await booksApi.addReview(book.id, {
        rating: Number(reviewForm.rating),
        comment: reviewForm.comment,
      });
      toast.success('Thanks! Your rating is saved.');
      setReviewForm({ rating: 5, comment: '' });
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (loading) return <FullPageLoader label="Loading the book…" />;
  if (error) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-16">
        <ErrorState message={error} onRetry={load} />
        <Link to="/" className="link mt-4 inline-block">
          Back to catalogue
        </Link>
      </div>
    );
  }
  if (!book) return null;

  return (
    <div className="mx-auto w-full max-w-6xl px-4 py-10 sm:px-6">
      <nav className="mb-6 text-sm text-ink-500" aria-label="Breadcrumb">
        <Link to="/" className="hover:text-brand-700">
          Catalogue
        </Link>
        <span className="mx-2" aria-hidden="true">
          /
        </span>
        <span className="text-ink-700">{book.title}</span>
      </nav>

      <div className="grid gap-8 lg:grid-cols-[300px_1fr]">
        <div>
          <BookCover title={book.title} coverUrl={book.coverUrl} className="h-80 w-full rounded-2xl shadow-card" />
          <div className="card mt-4 p-4">
            <p className="text-xs font-semibold uppercase tracking-wider text-ink-400">Availability</p>
            <p className="mt-1 text-2xl font-semibold text-ink-900">
              {book.availableCopies}{' '}
              <span className="text-sm font-normal text-ink-500">of {book.totalCopies} copies</span>
            </p>
            <p className="mt-1 text-xs text-ink-500">
              {book.availableCopies > 0 ? 'Ready to borrow today.' : 'All copies are out — join the waitlist.'}
            </p>
            {queue.length > 0 && (
              <p className="mt-2 text-xs font-medium text-amber-700">{queue.length} member(s) waiting</p>
            )}
          </div>
        </div>

        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-brand-600">
            {book.categoryName}
          </p>
          <h1 className="mt-2 font-display text-3xl font-semibold leading-tight text-ink-900 sm:text-4xl">
            {book.title}
          </h1>
          {book.subtitle && <p className="mt-1 text-lg text-ink-500">{book.subtitle}</p>}
          <p className="mt-2 text-base text-ink-600">{book.authors}</p>

          <div className="mt-3 flex flex-wrap items-center gap-3 text-sm text-ink-500">
            <span className="flex items-center gap-1.5">
              <Stars rating={book.avgRating} />
              <span className="font-semibold text-ink-800">{book.avgRating.toFixed(1)}</span>
              <span>({book.ratingCount})</span>
            </span>
            {book.publishYear && (
              <span className="text-ink-400">
                {book.publisher ? `${book.publisher} · ` : ''}
                {book.publishYear}
              </span>
            )}
          </div>

          <dl className="mt-6 grid grid-cols-2 gap-4 rounded-2xl border border-ink-100 bg-white p-5 text-sm sm:grid-cols-4">
            {[
              ['Language', book.language],
              ['Pages', book.pages || '—'],
              ['ISBN', book.isbn13 || '—'],
              ['Category', book.categoryName],
            ].map(([label, value]) => (
              <div key={label}>
                <dt className="text-[11px] font-semibold uppercase tracking-wider text-ink-400">{label}</dt>
                <dd className="mt-1 break-words font-medium text-ink-800">{value}</dd>
              </div>
            ))}
          </dl>

          <p className="mt-6 text-sm leading-relaxed text-ink-600">
            {book.description || 'No description has been added for this title yet.'}
          </p>

          {book.tags && (
            <div className="mt-4 flex flex-wrap gap-2">
              {book.tags.split(',').filter(Boolean).map((tag) => (
                <span key={tag} className="rounded-full bg-ink-50 px-3 py-1 text-xs font-medium text-ink-600">
                  #{tag.trim()}
                </span>
              ))}
            </div>
          )}

          <div className="mt-8 rounded-2xl border border-ink-100 bg-white p-5">
            {!user && (
              <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center sm:justify-between">
                <p className="text-sm text-ink-600">Sign in with your membership to borrow or reserve this title.</p>
                <Link to="/login" className="btn-primary btn-sm">
                  Sign in
                </Link>
              </div>
            )}

            {user && isStaff && (
              <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center sm:justify-between">
                <p className="text-sm text-ink-600">Staff view — issue or manage this copy from the circulation desk.</p>
                <Link to="/staff/circulation" className="btn-primary btn-sm">
                  Open circulation
                </Link>
              </div>
            )}

            {isStudent && (
              <div>
                {availableCopies.length > 0 ? (
                  <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
                    <div className="flex-1">
                      <label className="label" htmlFor="copy-select">
                        Choose a physical copy
                      </label>
                      <select
                        id="copy-select"
                        className="input"
                        value={selectedCopy}
                        onChange={(event) => setSelectedCopy(event.target.value)}
                      >
                        {availableCopies.map((copy) => (
                          <option key={copy.id} value={copy.id}>
                            {copy.accessionNo} · shelf {copy.shelf || '—'} · {copy.condition}
                          </option>
                        ))}
                      </select>
                    </div>
                    <button type="button" onClick={borrow} className="btn-primary" disabled={busy}>
                      {busy ? 'Issuing…' : 'Borrow this copy'}
                    </button>
                  </div>
                ) : (
                  <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center sm:justify-between">
                    <p className="text-sm text-ink-600">
                      Every copy is on loan. Join the queue and we will hold a copy for you when it returns.
                    </p>
                    <button type="button" onClick={reserve} className="btn-primary" disabled={busy}>
                      {busy ? 'Joining…' : 'Join the waitlist'}
                    </button>
                  </div>
                )}
                {!user.member && (
                  <p className="mt-3 text-xs text-rose-600">
                    No membership profile is linked to this account, so borrowing is unavailable.
                  </p>
                )}
              </div>
            )}
          </div>
        </div>
      </div>

      <section className="mt-12">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-xl font-semibold text-ink-900">Physical copies</h2>
          <span className="text-sm text-ink-500">{copies.length} in stock</span>
        </div>
        <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
          <table className="w-full min-w-[640px] border-collapse">
            <thead className="table-head">
              <tr>
                <th className="px-4 py-3">Accession</th>
                <th className="px-4 py-3">Shelf</th>
                <th className="px-4 py-3">Condition</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">QR</th>
              </tr>
            </thead>
            <tbody>
              {copies.map((copy) => (
                <tr key={copy.id}>
                  <td className="table-cell font-mono text-xs font-semibold text-ink-800">{copy.accessionNo}</td>
                  <td className="table-cell">{copy.shelf || '—'}</td>
                  <td className="table-cell">{copy.condition}</td>
                  <td className="table-cell">
                    <Badge tone={toneFor(copy.status)}>{titleCase(copy.status)}</Badge>
                  </td>
                  <td className="table-cell text-right">
                    <button type="button" className="btn-ghost btn-sm" onClick={() => setQrCopy(copy)}>
                      <Icon name="scan" className="h-4 w-4" /> Show
                    </button>
                  </td>
                </tr>
              ))}
              {copies.length === 0 && (
                <tr>
                  <td className="table-cell text-ink-500" colSpan={5}>
                    No copies registered for this title yet.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>

      <section className="mt-12 grid gap-8 lg:grid-cols-[1fr_360px]">
        <div>
          <h2 className="mb-4 text-xl font-semibold text-ink-900">Reviews</h2>
          {reviews.length === 0 ? (
            <EmptyState
              icon="★"
              title="No reviews yet"
              description="Members can review a title once they have borrowed and returned it."
            />
          ) : (
            <ul className="space-y-3">
              {reviews.map((review) => (
                <li key={review.id} className="card p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="text-sm font-semibold text-ink-800">{review.memberName}</p>
                    <span className="text-xs text-ink-400">{formatDate(review.createdAt)}</span>
                  </div>
                  <div className="mt-1 flex items-center gap-2">
                    <Stars rating={review.rating} />
                    <span className="text-xs text-ink-500">{review.rating}/5</span>
                  </div>
                  {review.comment && <p className="mt-2 text-sm text-ink-600">{review.comment}</p>}
                </li>
              ))}
            </ul>
          )}
        </div>

        {isStudent && (
          <form onSubmit={submitReview} className="card h-fit p-5">
            <h3 className="text-base font-semibold text-ink-900">Rate this title</h3>
            <p className="mt-1 text-xs text-ink-500">
              You need a completed loan of this title. One review per member; resubmitting updates it.
            </p>
            <div className="mt-4">
              <Field label="Rating" htmlFor="review-rating">
                <select
                  id="review-rating"
                  className="input"
                  value={reviewForm.rating}
                  onChange={(event) => setReviewForm({ ...reviewForm, rating: event.target.value })}
                >
                  {[5, 4, 3, 2, 1].map((value) => (
                    <option key={value} value={value}>
                      {value} star{value === 1 ? '' : 's'}
                    </option>
                  ))}
                </select>
              </Field>
            </div>
            <div className="mt-3">
              <Field label="Comment" htmlFor="review-comment" hint="Optional, up to 1000 characters.">
                <textarea
                  id="review-comment"
                  className="input min-h-24"
                  maxLength={1000}
                  value={reviewForm.comment}
                  onChange={(event) => setReviewForm({ ...reviewForm, comment: event.target.value })}
                  placeholder="What should another student know?"
                />
              </Field>
            </div>
            <button type="submit" className="btn-primary mt-4 w-full" disabled={busy}>
              {busy ? 'Saving…' : 'Submit review'}
            </button>
          </form>
        )}
      </section>

      <Modal
        open={Boolean(qrCopy)}
        onClose={() => setQrCopy(null)}
        title={`QR · ${qrCopy?.accessionNo || ''}`}
        description="Scan this at the desk to issue the copy without typing the accession number."
      >
        {qrCopy && (
          <div className="flex flex-col items-center gap-4">
            <img
              src={qrUrl('copy', qrCopy.accessionNo, 260)}
              alt={`QR code for copy ${qrCopy.accessionNo}`}
              className="h-56 w-56 rounded-xl border border-ink-100 bg-white p-2"
            />
            <p className="font-mono text-sm text-ink-600">SLMS:COPY:{qrCopy.accessionNo}</p>
          </div>
        )}
      </Modal>
    </div>
  );
}
