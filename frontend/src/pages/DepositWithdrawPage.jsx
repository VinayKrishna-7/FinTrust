import React, { useEffect, useState } from 'react';
import api from '../api/axiosClient';

export default function DepositWithdrawPage() {
  const [mode, setMode] = useState('deposit');
  const [accounts, setAccounts] = useState([]);
  const [accountNumber, setAccountNumber] = useState('');
  const [amount, setAmount] = useState('250.00');
  const [description, setDescription] = useState('');
  const [receipt, setReceipt] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const loadAccounts = async () => {
    const { data } = await api.get('/accounts');
    setAccounts(data);
    if (data.length > 0 && !accountNumber) setAccountNumber(data[0].accountNumber);
  };

  useEffect(() => { loadAccounts(); }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setReceipt(null);
    setLoading(true);
    try {
      const endpoint = mode === 'deposit' ? '/transactions/deposit' : '/transactions/withdraw';
      const { data } = await api.post(endpoint, {
        accountNumber,
        amount: Number(amount),
        description: description || (mode === 'deposit' ? 'Account deposit' : 'Account withdrawal'),
      });
      setReceipt(data);
      await loadAccounts();
    } catch (err) {
      setError(err.response?.data?.message || 'Transaction failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Deposit &amp; Withdraw</h1>
          <p className="page-subtitle">Add or withdraw funds from your accounts</p>
        </div>
      </div>

      <div className="tabs">
        <button className={`tab-btn ${mode === 'deposit' ? 'active' : ''}`} onClick={() => setMode('deposit')}>
          Deposit
        </button>
        <button className={`tab-btn ${mode === 'withdraw' ? 'active' : ''}`} onClick={() => setMode('withdraw')}>
          Withdraw
        </button>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {receipt && (
        <div className="alert alert-success">
          {receipt.transactionType} confirmed. Reference: <span className="mono">{receipt.referenceNumber}</span> —
          New balance: <strong className="tabular">${Number(receipt.balanceAfter).toFixed(2)}</strong>
        </div>
      )}

      <div className="card" style={{ maxWidth: 480 }}>
        <div className="card-title">{mode === 'deposit' ? 'Deposit Funds' : 'Withdraw Funds'}</div>
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Account</label>
            <select className="select" value={accountNumber} onChange={(e) => setAccountNumber(e.target.value)} required>
              {accounts.map((a) => (
                <option key={a.id} value={a.accountNumber}>
                  {a.accountNumber} ({a.accountType}) — ${Number(a.balance).toFixed(2)}
                </option>
              ))}
            </select>
          </div>
          <div className="form-group">
            <label className="form-label">Amount ($)</label>
            <input className="input tabular" type="number" step="0.01" min="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} required />
          </div>
          <div className="form-group">
            <label className="form-label">Memo (Optional)</label>
            <input className="input" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Optional note" />
          </div>
          <button className="btn btn-primary" type="submit" disabled={loading}>
            {loading ? 'Processing...' : mode === 'deposit' ? 'Deposit Funds' : 'Withdraw Funds'}
          </button>
        </form>
      </div>
    </div>
  );
}
