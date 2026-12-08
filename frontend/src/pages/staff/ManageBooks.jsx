import { useCallback, useEffect, useState } from 'react';
import { booksApi, qrUrl } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useToast } from '../../components/Toast.jsx';
import {
  Badge,
  EmptyState,
  ErrorState,
  Field,
  Modal,
  PageHeader,
  Pagination,
  Skeleton,
} from '../../components/ui.jsx';
import { titleCase, toneFor } from '../../utils/format.js';

const emptyBook = {
  title: '',
  subtitle: '',
  authors: '',
  isbn13: '',
  publisher: '',
  publishYear: '',
  language: 'English',
  pages: '',
  categoryId: '',
  description: '',
  coverUrl: '',
  tags: '',
};

export default function ManageBooks() {
  const toast = useToast();
  const [data, setData] = useState(null);
  const [categories, setCategories] = useState([]);
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(emptyBook);
  const [busy, setBusy] = useState(false);
  const [isbnInput, setIsbnInput] = useState('');

  const [copiesFor, setCopiesFor] = useState(null);
  const [copies, setCopies] = useState([]);
  const [copyForm, setCopyForm] = useState({ accessionNo: '', shelf: '', condition: 'GOOD' });

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data: result } = await booksApi.list({ q: query || undefined, page, size: 10 });
      setData(result);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [query, page]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    booksApi
      .categories()
      .then(({ data: list }) => setCategories(list))
      .catch(() => setCategories([]));
  }, []);

  const openCreate = () => {
    setEditing(null);
    setForm({ ...emptyBook, categoryId: categories[0]?.id || '' });
    setIsbnInput('');
    setFormOpen(true);
  };

  const openEdit = (book) => {
    setEditing(book);
    setForm({
      title: book.title || '',
      subtitle: book.subtitle || '',
      authors: book.authors || '',
      isbn13: book.isbn13 || '',
      publisher: book.publisher || '',
      publishYear: book.publishYear || '',
      language: book.language || 'English',
      pages: book.pages || '',
      categoryId: book.categoryId || '',
      description: book.description || '',
      coverUrl: book.coverUrl || '',
      tags: book.tags || '',
    });
    setIsbnInput(book.isbn13 || '');
    setFormOpen(true);
  };

  const lookupIsbn = async () => {
    if (!isbnInput.trim()) return;
    setBusy(true);
    try {
      const { data } = await booksApi.lookupIsbn(isbnInput.trim());
      if (!data.found) {
        toast.info('No metadata found for that ISBN. Type the details manually.');
        return;
      }
      setForm((current) => ({
        ...current,
        title: data.title || current.title,
        subtitle: data.subtitle || current.subtitle,
        authors: data.authors || current.authors,
        isbn13: data.isbn13 || current.isbn13,
        publisher: data.publisher || current.publisher,
        publishYear: data.publishYear || current.publishYear,
        pages: data.pages || current.pages,
        language: data.language || current.language,
        coverUrl: data.coverUrl || current.coverUrl,
        description: data.description || current.description,
      }));
      toast.success('Metadata filled from Open Library.');
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const submitBook = async (event) => {
    event.preventDefault();
    setBusy(true);
    const payload = {
      ...form,
      publishYear: form.publishYear ? Number(form.publishYear) : null,
      pages: form.pages ? Number(form.pages) : null,
      categoryId: Number(form.categoryId),
      isbn13: form.isbn13 || null,
    };
    try {
      if (editing) {
        await booksApi.update(editing.id, payload);
        toast.success('Title updated.');
      } else {
        await booksApi.create(payload);
        toast.success('Title added to the catalogue.');
      }
      setFormOpen(false);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const removeBook = async (book) => {
    if (!window.confirm(`Delete “${book.title}”? Titles with copies cannot be deleted.`)) return;
    try {
      await booksApi.remove(book.id);
      toast.success('Title deleted.');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  const openCopies = async (book) => {
    setCopiesFor(book);
    setCopyForm({ accessionNo: '', shelf: '', condition: 'GOOD' });
    try {
      const { data } = await booksApi.copies(book.id);
      setCopies(data);
    } catch (err) {
      toast.error(errorMessage(err));
      setCopies([]);
    }
  };

  const addCopy = async (event) => {
    event.preventDefault();
    if (!copiesFor) return;
    setBusy(true);
    try {
      await booksApi.addCopy(copiesFor.id, copyForm);
      toast.success('Copy registered.');
      setCopyForm({ accessionNo: '', shelf: '', condition: 'GOOD' });
      const { data } = await booksApi.copies(copiesFor.id);
      setCopies(data);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const markCopy = async (copy, status) => {
    try {
      await booksApi.updateCopy(copy.id, {
        accessionNo: copy.accessionNo,
        shelf: copy.shelf,
        condition: copy.condition,
        status,
      });
      toast.success(`Copy marked ${titleCase(status)}.`);
      const { data } = await booksApi.copies(copiesFor.id);
      setCopies(data);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Catalogue"
        title="Titles & physical copies"
        description="A book is a title; copies are the physical items that get borrowed, damaged or withdrawn."
        actions={
          <button type="button" className="btn-primary" onClick={openCreate}>
            Add a title
          </button>
        }
      />

      <div className="card mb-6 flex flex-col gap-3 p-4 sm:flex-row sm:items-end">
        <div className="flex-1">
          <label className="label" htmlFor="book-search">
            Search titles
          </label>
          <input
            id="book-search"
            className="input"
            value={query}
            onChange={(event) => {
              setQuery(event.target.value);
              setPage(0);
            }}
            placeholder="Title, author or tag"
          />
        </div>
        <button type="button" className="btn-secondary" onClick={load}>
          Refresh
        </button>
      </div>

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 6 }).map((_, index) => (
            <Skeleton key={index} className="h-16" />
          ))}
        </div>
      ) : !data?.hits?.length ? (
        <EmptyState
          icon="▥"
          title="No titles found"
          description="Add a title manually, or type an ISBN and fetch its metadata from Open Library."
          action={
            <button type="button" className="btn-primary" onClick={openCreate}>
              Add a title
            </button>
          }
        />
      ) : (
        <>
          <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
            <table className="w-full min-w-[900px] border-collapse">
              <thead className="table-head">
                <tr>
                  <th className="px-4 py-3">Title</th>
                  <th className="px-4 py-3">Category</th>
                  <th className="px-4 py-3">ISBN</th>
                  <th className="px-4 py-3">Copies</th>
                  <th className="px-4 py-3">Rating</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {data.hits.map(({ book }) => (
                  <tr key={book.id}>
                    <td className="table-cell">
                      <p className="font-semibold text-ink-800">{book.title}</p>
                      <p className="text-xs text-ink-400">{book.authors}</p>
                    </td>
                    <td className="table-cell">{book.categoryName}</td>
                    <td className="table-cell font-mono text-xs">{book.isbn13 || '—'}</td>
                    <td className="table-cell">
                      <Badge tone={book.availableCopies > 0 ? 'success' : 'warning'}>
                        {book.availableCopies}/{book.totalCopies} available
                      </Badge>
                    </td>
                    <td className="table-cell">{book.avgRating ? book.avgRating.toFixed(1) : '—'}</td>
                    <td className="table-cell">
                      <div className="flex justify-end gap-1.5">
                        <button type="button" className="btn-secondary btn-sm" onClick={() => openCopies(book)}>
                          Copies
                        </button>
                        <button type="button" className="btn-ghost btn-sm" onClick={() => openEdit(book)}>
                          Edit
                        </button>
                        <button type="button" className="btn-ghost btn-sm text-rose-600" onClick={() => removeBook(book)}>
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}

      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editing ? 'Edit title' : 'Add a title'}
        wide
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setFormOpen(false)}>
              Cancel
            </button>
            <button type="submit" form="book-form" className="btn-primary" disabled={busy}>
              {busy ? 'Saving…' : editing ? 'Save changes' : 'Add title'}
            </button>
          </>
        }
      >
        <form id="book-form" onSubmit={submitBook} className="space-y-4">
          <div className="flex flex-col gap-2 rounded-xl bg-ink-50 p-3 sm:flex-row sm:items-end">
            <div className="flex-1">
              <Field label="ISBN lookup" htmlFor="isbn-lookup" hint="Fetches metadata from Open Library; offline falls back to manual entry.">
                <input
                  id="isbn-lookup"
                  className="input"
                  value={isbnInput}
                  onChange={(event) => setIsbnInput(event.target.value)}
                  placeholder="9780131103627"
                />
              </Field>
            </div>
            <button type="button" className="btn-secondary" onClick={lookupIsbn} disabled={busy}>
              Fetch
            </button>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Title" htmlFor="book-title">
              <input
                id="book-title"
                className="input"
                required
                value={form.title}
                onChange={(event) => setForm({ ...form, title: event.target.value })}
              />
            </Field>
            <Field label="Subtitle" htmlFor="book-subtitle">
              <input
                id="book-subtitle"
                className="input"
                value={form.subtitle}
                onChange={(event) => setForm({ ...form, subtitle: event.target.value })}
              />
            </Field>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Authors" htmlFor="book-authors" hint="Comma separated">
              <input
                id="book-authors"
                className="input"
                required
                value={form.authors}
                onChange={(event) => setForm({ ...form, authors: event.target.value })}
              />
            </Field>
            <Field label="Category" htmlFor="book-category">
              <select
                id="book-category"
                className="input"
                required
                value={form.categoryId}
                onChange={(event) => setForm({ ...form, categoryId: event.target.value })}
              >
                <option value="">Choose…</option>
                {categories.map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
            </Field>
          </div>

          <div className="grid gap-4 sm:grid-cols-4">
            <Field label="ISBN" htmlFor="book-isbn">
              <input
                id="book-isbn"
                className="input font-mono text-xs"
                value={form.isbn13}
                onChange={(event) => setForm({ ...form, isbn13: event.target.value })}
              />
            </Field>
            <Field label="Publisher" htmlFor="book-publisher">
              <input
                id="book-publisher"
                className="input"
                value={form.publisher}
                onChange={(event) => setForm({ ...form, publisher: event.target.value })}
              />
            </Field>
            <Field label="Year" htmlFor="book-year">
              <input
                id="book-year"
                type="number"
                className="input"
                min="1400"
                max="2100"
                value={form.publishYear}
                onChange={(event) => setForm({ ...form, publishYear: event.target.value })}
              />
            </Field>
            <Field label="Pages" htmlFor="book-pages">
              <input
                id="book-pages"
                type="number"
                className="input"
                min="1"
                value={form.pages}
                onChange={(event) => setForm({ ...form, pages: event.target.value })}
              />
            </Field>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Language" htmlFor="book-language">
              <input
                id="book-language"
                className="input"
                value={form.language}
                onChange={(event) => setForm({ ...form, language: event.target.value })}
              />
            </Field>
            <Field label="Tags" htmlFor="book-tags" hint="Used by smart search and the recommender">
              <input
                id="book-tags"
                className="input"
                value={form.tags}
                onChange={(event) => setForm({ ...form, tags: event.target.value })}
                placeholder="operating systems, os, beginners"
              />
            </Field>
          </div>

          <Field label="Cover image URL" htmlFor="book-cover" hint="Optional. A generated cover is used when empty.">
            <input
              id="book-cover"
              className="input"
              value={form.coverUrl}
              onChange={(event) => setForm({ ...form, coverUrl: event.target.value })}
            />
          </Field>

          <Field label="Description" htmlFor="book-description">
            <textarea
              id="book-description"
              className="input min-h-24"
              value={form.description}
              onChange={(event) => setForm({ ...form, description: event.target.value })}
            />
          </Field>
        </form>
      </Modal>

      <Modal
        open={Boolean(copiesFor)}
        onClose={() => setCopiesFor(null)}
        title={copiesFor ? `Copies · ${copiesFor.title}` : ''}
        description="Accession numbers are unique and each copy carries its own QR code."
        wide
      >
        <form onSubmit={addCopy} className="mb-4 grid gap-3 rounded-xl bg-ink-50 p-3 sm:grid-cols-[1fr_1fr_1fr_auto] sm:items-end">
          <Field label="Accession no." htmlFor="copy-accession">
            <input
              id="copy-accession"
              className="input font-mono text-xs"
              required
              value={copyForm.accessionNo}
              onChange={(event) => setCopyForm({ ...copyForm, accessionNo: event.target.value })}
              placeholder="SLMS-2001"
            />
          </Field>
          <Field label="Shelf" htmlFor="copy-shelf">
            <input
              id="copy-shelf"
              className="input"
              value={copyForm.shelf}
              onChange={(event) => setCopyForm({ ...copyForm, shelf: event.target.value })}
              placeholder="CS-A03"
            />
          </Field>
          <Field label="Condition" htmlFor="copy-condition">
            <select
              id="copy-condition"
              className="input"
              value={copyForm.condition}
              onChange={(event) => setCopyForm({ ...copyForm, condition: event.target.value })}
            >
              <option value="GOOD">Good</option>
              <option value="FAIR">Fair</option>
              <option value="POOR">Poor</option>
            </select>
          </Field>
          <button type="submit" className="btn-primary" disabled={busy}>
            Add copy
          </button>
        </form>

        <div className="space-y-2">
          {copies.map((copy) => (
            <div key={copy.id} className="flex flex-col gap-2 rounded-xl border border-ink-100 p-3 sm:flex-row sm:items-center">
              <img
                src={qrUrl('copy', copy.accessionNo, 96)}
                alt={`QR for ${copy.accessionNo}`}
                className="h-14 w-14 rounded bg-white p-0.5"
              />
              <div className="flex-1">
                <p className="font-mono text-xs font-semibold text-ink-800">{copy.accessionNo}</p>
                <p className="text-xs text-ink-500">
                  Shelf {copy.shelf || '—'} · {copy.condition}
                </p>
              </div>
              <Badge tone={toneFor(copy.status)}>{titleCase(copy.status)}</Badge>
              {copy.status !== 'ON_LOAN' && (
                <div className="flex gap-1">
                  {copy.status !== 'AVAILABLE' && (
                    <button type="button" className="btn-secondary btn-sm" onClick={() => markCopy(copy, 'AVAILABLE')}>
                      Shelve
                    </button>
                  )}
                  {copy.status !== 'WITHDRAWN' && (
                    <button type="button" className="btn-ghost btn-sm" onClick={() => markCopy(copy, 'WITHDRAWN')}>
                      Withdraw
                    </button>
                  )}
                </div>
              )}
            </div>
          ))}
          {copies.length === 0 && <p className="text-sm text-ink-500">No copies registered yet.</p>}
        </div>
      </Modal>
    </div>
  );
}
