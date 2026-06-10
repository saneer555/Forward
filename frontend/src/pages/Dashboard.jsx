import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import axios from 'axios';
import { formatDistanceToNow } from 'date-fns';
import { StatusBadge } from '../components/StatusBadge';
import { FileText, Eye } from 'lucide-react';

export const Dashboard = () => {
  const [documents, setDocuments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [pollInterval, setPollInterval] = useState(3000); // Start at 3 seconds

  const fetchDocuments = async () => {
    try {
      const response = await axios.get('/api/documents/all?limit=50&offset=0');

      // Check if all documents are in terminal state
      const allTerminal = response.data.every(doc =>
        doc.status === 'COMPLETED' || doc.status === 'FAILED'
      );

      setDocuments(response.data);

      // Increase polling interval exponentially if all are terminal (stop after 30s)
      if (allTerminal) {
        setPollInterval(prev => Math.min(prev * 1.5, 30000));
      } else {
        setPollInterval(3000); // Reset to 3s if new documents are processing
      }
    } catch (error) {
      console.error('Failed to fetch documents', error);
      if (error.response?.status === 401 || error.response?.status === 403) {
        // Redirect to login on auth failure
        window.location.href = '/login';
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDocuments();
    // Poll for updates
    const interval = setInterval(fetchDocuments, pollInterval);
    return () => clearInterval(interval);
  }, [pollInterval]);

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="flex justify-between items-center mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Recent Documents</h1>
        <Link
          to="/upload"
          className="bg-blue-600 text-white px-4 py-2 rounded-md hover:bg-blue-700 text-sm font-medium"
        >
          Upload New
        </Link>
      </div>

      <div className="bg-white shadow overflow-hidden sm:rounded-md">
        {loading && documents.length === 0 ? (
          <div className="p-8 text-center text-gray-500">Loading documents...</div>
        ) : documents.length === 0 ? (
          <div className="p-8 text-center text-gray-500">
            No documents yet. Click Upload New to get started.
          </div>
        ) : (
          <ul className="divide-y divide-gray-200">
            {documents.map((doc) => (
              <li key={doc.id}>
                <Link to={`/documents/${doc.id}`} className="block hover:bg-gray-50">
                  <div className="px-4 py-4 sm:px-6 flex items-center justify-between">
                    <div className="flex items-center">
                      <FileText className="h-6 w-6 text-gray-400 mr-3" />
                      <div>
                        <p className="text-sm font-medium text-blue-600 truncate">
                          {doc.originalFilename}
                        </p>
                        <p className="text-sm text-gray-500 mt-1">
                          Uploaded {formatDistanceToNow(new Date(doc.startedAt), { addSuffix: true })}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center space-x-4">
                      <StatusBadge status={doc.status} />
                      <Eye className="h-5 w-5 text-gray-400" />
                    </div>
                  </div>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
};
