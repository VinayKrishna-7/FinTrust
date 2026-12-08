import React, { useEffect, useState } from 'react';
import { CreditCard } from 'lucide-react';
import api from '../api/axiosClient';
import StatusBadge from '../components/StatusBadge';

export default function AccountsPage() {
  const [accounts, setAccounts] = useState([]);
  const [selected, setSelected] = useState(null);
  const [accountType, setAccountType] = useState('SAVINGS');
  const [initialDeposit, setInitialDeposit] = useState('500');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const loadAccounts = async () => {
    const { data } = await api.get('/accounts');
    setAccounts(data);
    if (data.length > 0 && !selected) setSelected(data[0]);
  };

  useEffect(() => { loadAccounts(); }, []);

  const handleCreate = async (e) => {
    e.preventDefault();
    setMessage('');
    setError('');
    try {
      const { data } = await api.post('/accounts', {
        accountType,
        initialDeposit: Number(initialDeposit || 0),
      });
      setMessage(`Account ${data.accountNumber} (${data.accountType}) has been opened.`);
      await loadAccounts();
      setSelected(data);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to open account');
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Accounts</h1>
          <p className="page-subtitle">View account balances, open new accounts, and inspect details</p>
        </div>
      </div>

      {message && <div className="alert alert-success">{message}</div>}
      {error && <div className="alert alert-error">{error}</div>}

      {accounts.length > 0 && (
        <div className="grid grid-3" style={{ marginBottom: 20 }}>
          {accounts.map((acc) => (
            <div
              key={acc.id}
              onClick={() => setSelected(acc)}
              className={`account-tile ${selected?.id === acc.id ? 'selected' : ''}`}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
                <span style={{ fontSize: 12, fontWeight: 600, color: 'var(--text-muted)' }}>
                  {acc.accountType}
                </span>
                <StatusBadge status={acc.status} />
              </div>
              <div className="tabular" style={{ fontSize: '1.5rem', fontWeight: 700, letterSpacing: '-0.02em' }}>
                ${Number(acc.balance).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 12, color: 'var(--text-muted)', fontSize: 12.5 }}>
                <span className="mono">{acc.accountNumber}</span>
                <CreditCard size={15} />
              </div>
            </div>
          ))}
        </div>
      )}

      <div className="grid grid-2">
        <div className="card">
          <div className="card-title">Open a new account</div>
          <form onSubmit={handleCreate}>
            <div className="form-group">
              <label className="form-label">Account Type</label>
              <select className="select" value={accountType} onChange={(e) => setAccountType(e.target.value)}>
                <option value="SAVINGS">Savings Account</option>
                <option value="CURRENT">Current Account</option>
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Opening Deposit ($)</label>
              <input className="input tabular" type="number" min="0" step="0.01" value={initialDeposit} onChange={(e) => setInitialDeposit(e.target.value)} />
            </div>
            <button className="btn btn-primary" type="submit">Open Account</button>
          </form>
        </div>

        <div className="card">
          <div className="card-title">Account Details</div>
          {selected ? (
            <div>
              <div className="summary-row">
                <span style={{ color: 'var(--text-muted)' }}>Account Number</span>
                <strong className="mono">{selected.accountNumber}</strong>
              </div>
              <div className="summary-row">
                <span style={{ color: 'var(--text-muted)' }}>Account Holder</span>
                <span>{selected.ownerName}</span>
              </div>
              <div className="summary-row">
                <span style={{ color: 'var(--text-muted)' }}>Account Type</span>
                <span>{selected.accountType}</span>
              </div>
              <div className="summary-row">
                <span style={{ color: 'var(--text-muted)' }}>Status</span>
                <StatusBadge status={selected.status} />
              </div>
              <div className="summary-row">
                <span style={{ color: 'var(--text-muted)' }}>Available Balance</span>
                <strong className="tabular">${Number(selected.balance).toFixed(2)} {selected.currency}</strong>
              </div>
              <div className="summary-row">
                <span style={{ color: 'var(--text-muted)' }}>Opened On</span>
                <span>{new Date(selected.createdAt).toLocaleDateString()}</span>
              </div>
            </div>
          ) : (
            <p style={{ color: 'var(--text-muted)' }}>Select an account above to view its details.</p>
          )}
        </div>
      </div>
    </div>
  );
}
