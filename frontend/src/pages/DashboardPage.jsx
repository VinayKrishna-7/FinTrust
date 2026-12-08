import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Wallet, Landmark, ArrowLeftRight, ArrowUpRight, ArrowDownLeft } from 'lucide-react';
import api from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';
import StatusBadge from '../components/StatusBadge';

export default function DashboardPage() {
  const { user } = useAuth();
  const [accounts, setAccounts] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([api.get('/accounts'), api.get('/transactions/my?size=5')])
      .then(([accRes, txRes]) => {
        setAccounts(accRes.data || []);
        setTransactions(txRes.data?.content || []);
      })
      .finally(() => setLoading(false));
  }, []);

  const totalBalance = accounts.reduce((sum, a) => sum + Number(a.balance || 0), 0);
  const activeCount = accounts.filter((a) => a.status === 'ACTIVE').length;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Welcome back, {user?.username}</h1>
          <p className="page-subtitle">Here is a summary of your accounts and recent transactions</p>
        </div>
        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <Link to="/deposit-withdraw" className="btn btn-secondary">Deposit / Withdraw</Link>
          <Link to="/transfer" className="btn btn-primary">Send Money</Link>
        </div>
      </div>

      <div className="grid grid-3" style={{ marginBottom: 22 }}>
        <div className="card stat-card">
          <div>
            <div className="stat-label">Total Balance</div>
            <div className="stat-value">
              ${totalBalance.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </div>
          </div>
          <div className="stat-icon"><Wallet size={18} /></div>
        </div>
        <div className="card stat-card">
          <div>
            <div className="stat-label">Active Accounts</div>
            <div className="stat-value">{activeCount}</div>
          </div>
          <div className="stat-icon"><Landmark size={18} /></div>
        </div>
        <div className="card stat-card">
          <div>
            <div className="stat-label">Recent Activity</div>
            <div className="stat-value">{transactions.length}</div>
          </div>
          <div className="stat-icon"><ArrowLeftRight size={18} /></div>
        </div>
      </div>

      {loading ? (
        <div className="card">Loading your accounts...</div>
      ) : (
        <div className="grid grid-2">
          <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
            <div className="card-header" style={{ padding: '16px 20px', borderBottom: '1px solid var(--border)', marginBottom: 0 }}>
              <div className="card-title">Your Accounts</div>
              <Link to="/accounts" style={{ fontSize: 13, color: 'var(--primary)', fontWeight: 600 }}>
                Manage accounts →
              </Link>
            </div>
            {accounts.length === 0 ? (
              <p style={{ padding: 20, color: 'var(--text-muted)' }}>No accounts opened yet.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Account</th>
                      <th>Type</th>
                      <th>Status</th>
                      <th style={{ textAlign: 'right' }}>Balance</th>
                    </tr>
                  </thead>
                  <tbody>
                    {accounts.map((acc) => (
                      <tr key={acc.id}>
                        <td className="mono" style={{ fontWeight: 600 }}>{acc.accountNumber}</td>
                        <td>{acc.accountType}</td>
                        <td><StatusBadge status={acc.status} /></td>
                        <td className="tabular" style={{ textAlign: 'right', fontWeight: 700 }}>
                          ${Number(acc.balance).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
            <div className="card-header" style={{ padding: '16px 20px', borderBottom: '1px solid var(--border)', marginBottom: 0 }}>
              <div className="card-title">Recent Transactions</div>
              <Link to="/transactions" style={{ fontSize: 13, color: 'var(--primary)', fontWeight: 600 }}>
                View all →
              </Link>
            </div>
            {transactions.length === 0 ? (
              <p style={{ padding: 20, color: 'var(--text-muted)' }}>No transactions yet.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Transaction</th>
                      <th>Type</th>
                      <th style={{ textAlign: 'right' }}>Amount</th>
                    </tr>
                  </thead>
                  <tbody>
                    {transactions.map((tx) => {
                      const isCredit = tx.transactionType === 'DEPOSIT' || tx.transactionType === 'TRANSFER_IN';
                      return (
                        <tr key={tx.id}>
                          <td>
                            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                              <span style={{ color: isCredit ? 'var(--success)' : 'var(--text-muted)', display: 'grid', placeItems: 'center' }}>
                                {isCredit ? <ArrowDownLeft size={15} /> : <ArrowUpRight size={15} />}
                              </span>
                              <div>
                                <div style={{ fontWeight: 500 }}>{tx.description || tx.transactionType}</div>
                                <div className="mono" style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                                  {tx.referenceNumber}
                                </div>
                              </div>
                            </div>
                          </td>
                          <td><StatusBadge status={tx.transactionType} /></td>
                          <td className="tabular" style={{ textAlign: 'right', fontWeight: 700, color: isCredit ? 'var(--success)' : 'var(--text)' }}>
                            {isCredit ? '+' : '-'}${Number(tx.amount).toFixed(2)}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
