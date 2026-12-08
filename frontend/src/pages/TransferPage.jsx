import React, { useEffect, useState } from 'react';
import api from '../api/axiosClient';
import StatusBadge from '../components/StatusBadge';

const newUuid = () => (crypto.randomUUID ? crypto.randomUUID() : `tx-${Date.now()}-${Math.random()}`);

export default function TransferPage() {
  const [accounts, setAccounts] = useState([]);
  const [senderAccountNumber, setSenderAccountNumber] = useState('');
  const [receiverAccountNumber, setReceiverAccountNumber] = useState('FT2000000001');
  const [amount, setAmount] = useState('100.00');
  const [description, setDescription] = useState('');
  const [idempotencyKey, setIdempotencyKey] = useState(newUuid());
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const loadAccounts = async () => {
    const { data } = await api.get('/accounts');
    setAccounts(data);
    if (data.length > 0 && !senderAccountNumber) {
      setSenderAccountNumber(data[0].accountNumber);
    }
  };

  useEffect(() => { loadAccounts(); }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const { data } = await api.post(
        '/transactions/transfer',
        {
          senderAccountNumber,
          receiverAccountNumber,
          amount: Number(amount),
          description: description || 'Account transfer',
        },
        { headers: { 'Idempotency-Key': idempotencyKey } }
      );
      setResult(data);
      setIdempotencyKey(newUuid());
      await loadAccounts();
    } catch (err) {
      setError(err.response?.data?.message || 'Transfer could not be completed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Transfer Money</h1>
          <p className="page-subtitle">Send funds between FinTrust accounts</p>
        </div>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {result && (
        <div className="alert alert-success">
          Transfer completed. Reference: <span className="mono">{result.referenceNumber}</span> —
          Remaining balance: <strong className="tabular">${Number(result.senderBalanceAfter || 0).toFixed(2)}</strong>
        </div>
      )}

      <div className="grid grid-2">
        <div className="card">
          <div className="card-title">Transfer Details</div>
          <form onSubmit={handleSubmit}>
            <div className="form-group">
              <label className="form-label">From Account</label>
              <select className="select" value={senderAccountNumber} onChange={(e) => setSenderAccountNumber(e.target.value)} required>
                {accounts.map((a) => (
                  <option key={a.id} value={a.accountNumber}>
                    {a.accountNumber} ({a.accountType}) — ${Number(a.balance).toFixed(2)}
                  </option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Recipient Account Number</label>
              <input className="input mono" value={receiverAccountNumber} onChange={(e) => setReceiverAccountNumber(e.target.value)} placeholder="e.g. FT2000000001" required />
            </div>
            <div className="form-group">
              <label className="form-label">Amount ($)</label>
              <input className="input tabular" type="number" step="0.01" min="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} required />
            </div>
            <div className="form-group">
              <label className="form-label">Note (Optional)</label>
              <input className="input" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="e.g. Monthly rent" />
            </div>
            <button className="btn btn-primary" type="submit" disabled={loading}>
              {loading ? 'Sending...' : 'Confirm Transfer'}
            </button>
          </form>
        </div>

        <div className="card">
          <div className="card-title">Transfer Summary</div>
          <div>
            <div className="summary-row">
              <span style={{ color: 'var(--text-muted)' }}>From</span>
              <span className="mono">{senderAccountNumber || '—'}</span>
            </div>
            <div className="summary-row">
              <span style={{ color: 'var(--text-muted)' }}>To</span>
              <span className="mono">{receiverAccountNumber || '—'}</span>
            </div>
            <div className="summary-row">
              <span style={{ color: 'var(--text-muted)' }}>Amount</span>
              <strong className="tabular">${Number(amount || 0).toFixed(2)}</strong>
            </div>
            <div className="summary-row">
              <span style={{ color: 'var(--text-muted)' }}>Transfer Fee</span>
              <span>$0.00</span>
            </div>
            <div className="summary-row">
              <span style={{ color: 'var(--text-muted)' }}>Delivery</span>
              <span>Instant</span>
            </div>
          </div>

          {result && (
            <div style={{ marginTop: 18, padding: 14, background: 'var(--surface-subtle)', border: '1px solid var(--border)', borderRadius: 6 }}>
              <div style={{ fontSize: 12.5, fontWeight: 600, marginBottom: 8 }}>Latest Receipt</div>
              <div className="summary-row">
                <span style={{ color: 'var(--text-muted)' }}>Status</span>
                <StatusBadge status={result.status} />
              </div>
              <div className="summary-row">
                <span style={{ color: 'var(--text-muted)' }}>Reference</span>
                <span className="mono">{result.referenceNumber}</span>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
