import { useState, useEffect } from "react";
import { Outlet, useNavigate, useLocation, useParams } from "react-router-dom";
import { getCurrentAdmin, type AdminProfile } from "../../services/api";

const SIDEBAR_WIDTH = "lg:w-96";

interface NavItem {
  label: string;
  path: string;
}

const NAV_ITEMS: NavItem[] = [
  { label: "Ana Sayfa", path: "" },
  { label: "Takvim", path: "calendar" },
  { label: "Çalışma Saatleri", path: "working-hours" },
  { label: "Çalışanlar", path: "barbers" },
  { label: "Kara Liste", path: "blacklist" },
  { label: "Ayarlar", path: "settings" },
];

export interface AdminOutletContext {
  adminProfile: AdminProfile;
  updateShopName: (name: string) => void;
}

export default function AdminLayout() {
  const navigate = useNavigate();
  const location = useLocation();
  const { slug } = useParams<{ slug: string }>();

  const [adminProfile, setAdminProfile] = useState<AdminProfile | null>(null);
  const [checkingAuth, setCheckingAuth] = useState(true);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  useEffect(() => {
    const token = localStorage.getItem("adminToken");
    if (!token) {
      navigate(slug ? `/${slug}` : "/", { replace: true });
      return;
    }

    let isMounted = true;

    const verifyAdmin = async () => {
      try {
        const profile = await getCurrentAdmin();
        if (!isMounted) return;

        if (slug && profile.shopSlug.toLowerCase() !== slug.toLowerCase()) {
          navigate(`/${profile.shopSlug}/admin`, { replace: true });
          return;
        }

        setAdminProfile(profile);
      } catch {
        localStorage.removeItem("adminToken");
        if (isMounted) {
          navigate(slug ? `/${slug}` : "/", { replace: true });
        }
      } finally {
        if (isMounted) setCheckingAuth(false);
      }
    };

    verifyAdmin();

    return () => {
      isMounted = false;
    };
  }, [slug, navigate]);

  if (checkingAuth || !adminProfile) {
    return (
      <div className="min-h-dvh bg-[#F6F5EFFF] flex items-center justify-center p-4 text-center">
        <p className="text-xl font-black uppercase tracking-widest animate-pulse text-[#1A1A1A]">
          YETKİ DOĞRULANIYOR...
        </p>
      </div>
    );
  }

  const shopName = adminProfile.shopName;
  const basePath = `/${slug}/admin`;

  const getFullPath = (item: NavItem) =>
    item.path ? `${basePath}/${item.path}` : basePath;

  const isActive = (item: NavItem) => {
    const fullPath = getFullPath(item);
    if (item.path === "") {
      return (
        location.pathname === fullPath || location.pathname === `${fullPath}/`
      );
    }
    return location.pathname.startsWith(fullPath);
  };

  const handleLogout = () => {
    setMobileMenuOpen(false);
    localStorage.removeItem("adminToken");
    navigate(`/${slug}`);
  };

  const updateShopName = (newName: string) => {
    setAdminProfile((prev) => (prev ? { ...prev, shopName: newName } : prev));
  };

  return (
    <div className="min-h-dvh bg-[#F6F5EFFF] text-gray-900 font-sans flex flex-col lg:flex-row">
      {/* MOBİL ÜST BAR */}
      <header className="sticky top-0 z-30 bg-[#1A1A1A] text-white px-4 py-3 flex items-center justify-between gap-3 border-b border-gray-800 lg:hidden">
        <span
          className="text-lg font-black tracking-widest uppercase truncate"
          title={shopName}
        >
          {shopName}
        </span>
        <button
          type="button"
          onClick={() => setMobileMenuOpen((prev) => !prev)}
          aria-label={mobileMenuOpen ? "Menüyü Kapat" : "Menüyü Aç"}
          aria-expanded={mobileMenuOpen}
          className="w-11 h-11 shrink-0 flex items-center justify-center border border-gray-700 text-xl font-black cursor-pointer"
        >
          {mobileMenuOpen ? "✕" : "☰"}
        </button>
      </header>

      {/* MOBİL MENÜ KARARTMA */}
      {mobileMenuOpen && (
        <div
          onClick={() => setMobileMenuOpen(false)}
          className="fixed inset-0 bg-black/60 z-40 lg:hidden"
          aria-hidden="true"
        />
      )}

      {/* SOL SABİT SIDEBAR */}
      <aside
        className={`fixed inset-y-0 left-0 z-50 w-72 max-w-[85vw] ${SIDEBAR_WIDTH} shrink-0 bg-[#1A1A1A] text-white flex flex-col justify-between p-6 lg:p-8 border-r border-gray-800 overflow-y-auto transition-transform duration-200 lg:static lg:translate-x-0 lg:z-auto ${
          mobileMenuOpen ? "translate-x-0" : "-translate-x-full"
        }`}
      >
        <div>
          <div className="flex items-center justify-between gap-3 mb-8 lg:mb-12">
            <h1
              className="text-2xl font-black tracking-widest uppercase truncate"
              title={shopName}
            >
              {shopName}
            </h1>
            <button
              type="button"
              onClick={() => setMobileMenuOpen(false)}
              aria-label="Menüyü Kapat"
              className="lg:hidden w-10 h-10 shrink-0 flex items-center justify-center border border-gray-700 text-lg font-black cursor-pointer"
            >
              ✕
            </button>
          </div>

          <nav className="space-y-4 font-bold text-sm tracking-wide">
            {NAV_ITEMS.map((item) => (
              <button
                key={item.label}
                onClick={() => {
                  setMobileMenuOpen(false);
                  navigate(getFullPath(item));
                }}
                className={`w-full text-left px-4 py-3 transition-colors cursor-pointer ${
                  isActive(item)
                    ? "bg-[#F6F5EFFF] text-gray-900"
                    : "hover:bg-gray-800 text-gray-300"
                }`}
              >
                {item.label}
              </button>
            ))}
          </nav>
        </div>

        <button
          onClick={handleLogout}
          className="text-left px-4 py-3 text-red-400 font-bold hover:bg-gray-800 transition cursor-pointer"
        >
          Çıkış Yap
        </button>
      </aside>

      {/* SAĞ DİNAMİK İÇERİK ALANI */}
      <main className="flex-1 min-w-0 p-4 sm:p-6 lg:p-12 overflow-y-auto">
        <Outlet
          context={{ adminProfile, updateShopName } satisfies AdminOutletContext}
        />
      </main>
    </div>
  );
}
