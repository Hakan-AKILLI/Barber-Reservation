import { useState, useEffect } from "react";
import { Outlet, useNavigate, useLocation, useParams } from "react-router-dom";
import { getCurrentAdmin, type AdminProfile } from "../../services/api";

const SIDEBAR_WIDTH = "w-96";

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

        if (slug && profile.shopSlug !== slug) {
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
      <div className="min-h-screen bg-[#F6F5EFFF] flex items-center justify-center">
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
    localStorage.removeItem("adminToken");
    navigate(`/${slug}`);
  };

  const updateShopName = (newName: string) => {
    setAdminProfile((prev) => (prev ? { ...prev, shopName: newName } : prev));
  };

  return (
    <div className="min-h-screen bg-[#F6F5EFFF] text-gray-900 font-sans flex">
      {/* SOL SABİT SIDEBAR */}
      <aside
        className={`${SIDEBAR_WIDTH} shrink-0 bg-[#1A1A1A] text-white flex flex-col justify-between p-8 border-r border-gray-800`}
      >
        <div>
          <h1
            className="text-2xl font-black tracking-widest uppercase mb-12 truncate"
            title={shopName}
          >
            {shopName}
          </h1>

          <nav className="space-y-4 font-bold text-sm tracking-wide">
            {NAV_ITEMS.map((item) => (
              <button
                key={item.label}
                onClick={() => navigate(getFullPath(item))}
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
      <main className="flex-1 min-w-0 p-12 overflow-y-auto">
        <Outlet
          context={{ adminProfile, updateShopName } satisfies AdminOutletContext}
        />
      </main>
    </div>
  );
}
