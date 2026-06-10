import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ProtectedRoute } from './components/ProtectedRoute';
import { Navbar } from './components/Navbar';
import { Login } from './pages/Login';
import { Audit } from './pages/Audit';
import { Dashboard } from './pages/Dashboard';
import { Upload } from './pages/Upload';
import { DocumentDetail } from './pages/DocumentDetail';
import { Analytics } from './pages/Analytics';
import { ShareManagement } from './pages/ShareManagement';
import { Billing } from './pages/Billing';

const AppLayout = ({ children }) => {
  const { user } = useAuth();
  return (
    <div className="min-h-screen bg-gray-50 font-sans text-gray-900">
      {user && <Navbar />}
      <main>{children}</main>
    </div>
  );
};

function App() {
  return (
    <AuthProvider>
      <Router>
        <AppLayout>
          <Routes>
            <Route path="/" element={<Audit />} />
            <Route path="/login" element={<Login />} />

            <Route element={<ProtectedRoute />}>
              <Route path="/dashboard" element={<Dashboard />} />
              <Route path="/upload" element={<Upload />} />
              <Route path="/documents/:id" element={<DocumentDetail />} />
              <Route path="/analytics" element={<Analytics />} />
              <Route path="/shares" element={<ShareManagement />} />
              <Route path="/billing" element={<Billing />} />
            </Route>
          </Routes>
        </AppLayout>
      </Router>
    </AuthProvider>
  );
}

export default App;
