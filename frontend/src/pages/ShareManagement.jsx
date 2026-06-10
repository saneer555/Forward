import { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import axios from 'axios';
import { Share2, Copy, Trash2, Plus } from 'lucide-react';

export const ShareManagement = () => {
  const navigate = useNavigate();
  const [shares, setShares] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [copiedId, setCopiedId] = useState(null);

  useEffect(() => {
    const fetchShares = async () => {
      try {
        const response = await axios.get('/api/share-links');
        setShares(response.data);
        setError('');
      } catch (err) {
        console.error('Failed to fetch shares', err);
        if (err.response?.status === 401) {
          navigate('/login');
          return;
        }
        setError('Failed to load share links');
      } finally {
        setLoading(false);
      }
    };

    fetchShares();
  }, [navigate]);

  const handleCopy = (token) => {
    const url = `${window.location.origin}/s/${token}`;
    navigator.clipboard.writeText(url).then(() => {
      setCopiedId(token);
      setTimeout(() => setCopiedId(null), 2000);
    });
  };

  const handleDelete = async (shareId) => {
    if (!confirm('Are you sure you want to delete this share link?')) return;

    try {
      await axios.delete(`/api/share-links/${shareId}`);
      setShares(shares.filter(s => s.id !== shareId));
    } catch (err) {
      setError('Failed to delete share link');
    }
  };

  if (loading) {
    return <div className="p-8 text-center">Loading share links...</div>;
  }

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="flex justify-between items-center mb-6">
        <div>
          <h1 className="text-3xl font-bold text-gray-900 flex items-center">
            <Share2 className="w-8 h-8 mr-3 text-blue-600" />
            Share Links
          </h1>
          <p className="text-gray-600 mt-2">Manage document share links and access permissions</p>
        </div>
        <Link
          to="/documents"
          className="inline-flex items-center px-4 py-2 border border-transparent text-sm font-medium rounded-md shadow-sm text-white bg-blue-600 hover:bg-blue-700"
        >
          <Plus className="w-4 h-4 mr-2" />
          Create Share Link
        </Link>
      </div>

      {error && (
        <div className="mb-4 bg-red-50 border border-red-200 text-red-700 px-4 py-3 rounded">
          {error}
        </div>
      )}

      <div className="bg-white rounded-lg shadow overflow-hidden">
        {shares.length === 0 ? (
          <div className="p-12 text-center">
            <Share2 className="mx-auto h-12 w-12 text-gray-400" />
            <p className="mt-4 text-gray-500">No share links yet</p>
            <p className="text-sm text-gray-400 mt-2">
              Create share links from the document detail page to share with others
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead>
                <tr className="bg-gray-50 border-b border-gray-200">
                  <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Document</th>
                  <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Link</th>
                  <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Views</th>
                  <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Expires</th>
                  <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Actions</th>
                </tr>
              </thead>
              <tbody>
                {shares.map((share) => (
                  <tr key={share.id} className="border-b border-gray-200 hover:bg-gray-50">
                    <td className="px-6 py-4 text-sm text-gray-900">{share.documentId}</td>
                    <td className="px-6 py-4 text-sm">
                      <code className="text-xs bg-gray-100 px-2 py-1 rounded">
                        /s/{share.token.substring(0, 8)}...
                      </code>
                    </td>
                    <td className="px-6 py-4 text-sm text-gray-900">{share.viewCount}</td>
                    <td className="px-6 py-4 text-sm text-gray-600">
                      {share.expiresAt ? new Date(share.expiresAt).toLocaleDateString() : 'Never'}
                    </td>
                    <td className="px-6 py-4 text-sm space-x-2">
                      <button
                        onClick={() => handleCopy(share.token)}
                        className="inline-flex items-center px-2 py-1 border border-gray-300 text-xs font-medium rounded text-gray-700 bg-white hover:bg-gray-50"
                      >
                        <Copy className="w-3 h-3 mr-1" />
                        {copiedId === share.token ? 'Copied!' : 'Copy'}
                      </button>
                      <button
                        onClick={() => handleDelete(share.id)}
                        className="inline-flex items-center px-2 py-1 border border-red-300 text-xs font-medium rounded text-red-700 bg-white hover:bg-red-50"
                      >
                        <Trash2 className="w-3 h-3 mr-1" />
                        Delete
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

