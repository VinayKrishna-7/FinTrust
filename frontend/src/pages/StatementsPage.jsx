import React, { useEffect, useState } from 'react';
import { Download } from 'lucide-react';
import api from '../api/axiosClient';
import StatusBadge from '../components/StatusBadge';

export default function StatementsPage() {
  const today = new Date().toISOString().slice(0, 10);
  const thirtyDaysAgo = new Date(Date.now() - 30 * 86400000).toISOString().slice(0, 10);

  const [accounts, setAccounts] = useState([]);
  const [accountNumber, setAccountNumber] = useState('');
  const [startDate, setStartDate] = useState(thirtyDaysAgo);
  const [endDate, setEndDate] = useState(today);
  const [statement, setStatement] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/accounts').then((res) => {
      const list = res.data || [];
      setAccounts(list);
      if (list.length > 0) setAccountNumber(list[0].accountNumber);
    });
  }, []);

  const fetchPreview = async (e) => {
    if (e) e.preventDefault();
    setError('');
    try {
      const { data } = await api.get(`/statements/${accountNumber}`, {
        params: { startDate, endDate },
      });
      setStatement(data);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load statement');
    }
  };

  const downloadPdf = async () => {
    setError('');
    try {
      const res = await api.get(`/statements/${accountNumber}/pdf`, {
        params: { startDate, endDate },
        responseType: 'blob',
      });
      const blob = new Blob([res.data], { type: 'application/pdf' });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `FinTrust_Statement_${accountNumber}_${startDate}_to_${endDate}.pdf`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setError('Failed to download PDF statement');
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Statements</h1>
          <p className="page-subtitle">Generate and download account statements as PDF</p>
        </div>
      </div>

      {error && <div className="alert alert-error">{error}</div>}

      <div className="card" style={{ marginBottom: 20 }}>
        <form onSubmit={fetchPreview} style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'flex-end' }}>
          <div className="form-group" style={{ marginBottom: 0, minWidth: 230 }}>
            <label className="form-label">Account</label>
            <select className="select" value={accountNumber} onChange={(e) => setAccountNumber(e.target.value)}>
              {accounts.map((a) => (
                <option key={a.id} value={a.accountNumber}>{a.accountNumber} ({a.accountType})</option>
              ))}
            </select>
          </div>
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">From</label>
            <input className="input" type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} required />
          </div>
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">To</label>
            <input className="input" type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} required />
          </div>
          <button type="submit" className="btn btn-secondary">View Statement</button>
          <button type="button" className="btn btn-primary" onClick={downloadPdf} disabled={!accountNumber}>
            <Download size={15} /> Download PDF
          </button>
        </form>
      </div>

      {statement && (
        <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
          <div style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            padding: '14px 20px',
            borderBottom: '1px solid var(--border)',
            background: 'var(--surface-subtle)',
            flexWrap: 'wrap',
            gap: 10,
          }}>
            <div>
              <strong>{statement.accountHolderName}</strong>
              <span className="mono" style={{ marginLeft: 10, color: 'var(--text-muted)' }}>
                {statement.accountNumber} ({statement.accountType})
              </span>
            </div>
            <div className="tabular">
              Current Balance: <strong>${Number(statement.currentBalance).toFixed(2)}</strong>
            </div>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Reference</th>
                  <th>Type</th>
                  <th style={{ textAlign: 'right' }}>Amount</th>
                  <th style={{ textAlign: 'right' }}>Balance</th>
                  <th>Description</th>
                </tr>
              </thead>
              <tbody>
                {statement.transactions.length === 0 ? (
                  <tr><td colSpan="6" style={{ color: 'var(--text-muted)' }}>No transactions in this date range.</td></tr>
                ) : (
                  statement.transactions.map((tx) => (
                    <tr key={tx.id}>
                      <td>{new Date(tx.createdAt).toLocaleString()}</td>
                      <td className="mono">{tx.referenceNumber}</td>
                      <td><StatusBadge status={tx.transactionType} /></td>
                      <td className="tabular" style={{ textAlign: 'right' }}>${Number(tx.amount).toFixed(2)}</td>
                      <td className="tabular" style={{ textAlign: 'right' }}>${Number(tx.balanceAfter).toFixed(2)}</td>
                      <td>{tx.description}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
