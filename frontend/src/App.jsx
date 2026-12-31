import React, { useState, useEffect, useRef } from "react";
import { BriefcaseBusiness, ChevronDown, FileText, Sparkles, Upload } from "lucide-react";

const API_BASE_URL = "http://localhost:8080/api/orchestrator";
let refreshRequest = null;

async function renewAccessToken() {
  if (!refreshRequest) {
    refreshRequest = fetch(`${API_BASE_URL}/auth/refresh`, {
      method: "POST",
      credentials: "include",
    })
      .then(async (response) => {
        const data = await response.json();
        if (!response.ok || !data.jwt) {
          throw new Error(data.message || "Your session has expired.");
        }
        localStorage.setItem("jwtToken", data.jwt);
        return data.jwt;
      })
      .finally(() => {
        refreshRequest = null;
      });
  }
  return refreshRequest;
}

async function fetchWithAuth(url, options = {}) {
  const headers = new Headers(options.headers || {});
  const accessToken = localStorage.getItem("jwtToken");
  if (accessToken) headers.set("Authorization", `Bearer ${accessToken}`);

  const requestOptions = { ...options, headers, credentials: "include" };
  const response = await fetch(url, requestOptions);
  if (response.status !== 401) return response;

  try {
    const renewedToken = await renewAccessToken();
    headers.set("Authorization", `Bearer ${renewedToken}`);
    const retriedResponse = await fetch(url, requestOptions);
    if (retriedResponse.status === 401) throw new Error("Your session has expired.");
    return retriedResponse;
  } catch (error) {
    localStorage.removeItem("jwtToken");
    localStorage.removeItem("user");
    window.dispatchEvent(new Event("auth-expired"));
    throw error;
  }
}

export default function LandingPage() {
  const [isLoggedIn, setIsLoggedIn] = useState(false);
  const [user, setUser] = useState(null);
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const accountMenuRef = useRef(null);
  const [bannerIndex, setBannerIndex] = useState(0);
  const [resumeFile, setResumeFile] = useState(null);
  const [resumeFileName, setResumeFileName] = useState("");
  const [resumeStatus, setResumeStatus] = useState("");
  const [isUploadingResume, setIsUploadingResume] = useState(false);

  const banners = [
    "Increase resume ATS score",
    "Tailor resume to each job post",
    "Bulk apply",
  ];

  useEffect(() => {
    const interval = setInterval(() => {
      setBannerIndex((prev) => (prev + 1) % banners.length);
    }, 2500);
    return () => clearInterval(interval);
  }, []);

  useEffect(() => {
    if (!dropdownOpen) return;

    const handlePointerDown = (event) => {
      if (!accountMenuRef.current?.contains(event.target)) {
        setDropdownOpen(false);
      }
    };
    const handleKeyDown = (event) => {
      if (event.key === "Escape") setDropdownOpen(false);
    };

    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [dropdownOpen]);

  useEffect(() => {
    // Initialize Google Sign-In
    if (window.google) {
      window.google.accounts.id.initialize({
        client_id: '423719913622-70jnp18snlqp5tim1df6shq4ddd9ab5p.apps.googleusercontent.com', // Replace with your actual client ID
        callback: handleCredentialResponse
      });
      window.google.accounts.id.renderButton(
        document.getElementById('google-signin-button'),
        { theme: 'outline', size: 'large' }
      );
    }
  }, []);

  
    // Decode the JWT token to get user info
    /*const decoded = JSON.parse(atob(response.credential.split('.')[1]));
    setUser(decoded);
    setIsLoggedIn(true);*/
  const handleCredentialResponse = async (response) => {
      try {
        const res = await fetch(`${API_BASE_URL}/Auth/google`, {
          method: "POST",
          credentials: "include",
          headers:{
            "Content-Type": "application/json"
          },
          body: JSON.stringify({ 
            token: response.credential
          }),
          }
        );

        const data = await res.json();

        if(data.status === "success"){
          //Save jwt token recieved from backend to local storage
          localStorage.setItem("jwtToken", data.jwt);
          localStorage.setItem("user", JSON.stringify(data.user));
          setUser(data.user);
          setIsLoggedIn(true);
        } else if (data.status === "new_user") {
          const confirmRegister = window.confirm(`User not found.\nDo you want to register as ${data.email}?`);

          if (confirmRegister) {
            const regRes = await fetch(`${API_BASE_URL}/auth/register`, {
              method: "POST",
              credentials: "include",
              headers: {
                "Content-Type": "application/json",
              },
              body: JSON.stringify({
                token: response.credential,
                email: data.email,
                name: data.name,
              }),
            });

            const regData = await regRes.json();

            localStorage.setItem("jwtToken", regData.jwt);
            localStorage.setItem("user", JSON.stringify(regData.user));
            setUser(regData.user);
            setIsLoggedIn(true);
        }
        } else {
          console.error("Authentication failed", data.message);
        }
      } catch (error) {
        console.error("Log in failed", error);
      }
  };

  useEffect(() => {
    const jwt = localStorage.getItem("jwtToken");
    const savedUser = localStorage.getItem("user");
    if (jwt && savedUser) {
      setUser(JSON.parse(savedUser));
      setIsLoggedIn(true);
    }
  }, []);

  useEffect(() => {
    const handleExpiredSession = () => {
      setIsLoggedIn(false);
      setUser(null);
      setDropdownOpen(false);
      setResumeFileName("");
      setResumeStatus("Your session expired. Please sign in again.");
    };
    window.addEventListener("auth-expired", handleExpiredSession);
    return () => window.removeEventListener("auth-expired", handleExpiredSession);
  }, []);

  useEffect(() => {
    if (!isLoggedIn) return;

    // Load the saved filename for the account represented by the access token.
    fetchWithAuth(`${API_BASE_URL}/resume`)
      .then((response) => {
        if (!response.ok) throw new Error("Could not load resume status.");
        return response.json();
      })
      .then((data) => setResumeFileName(data.fileName || ""))
      .catch((error) => setResumeStatus(error.message));
  }, [isLoggedIn]);

  const handleResumeUpload = async (event) => {
    event.preventDefault();
    if (!resumeFile) {
      setResumeStatus("Choose a PDF or DOCX file first.");
      return;
    }

    setIsUploadingResume(true);
    setResumeStatus("");
    const formData = new FormData();
    formData.append("file", resumeFile);

    try {
      // Do not set Content-Type manually; the browser adds the multipart boundary.
      const response = await fetchWithAuth(`${API_BASE_URL}/resume`, {
        method: "POST",
        body: formData,
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.message || "Resume upload failed.");

      setResumeFileName(data.fileName);
      setResumeFile(null);
      event.target.reset();
      setResumeStatus("Resume uploaded successfully.");
    } catch (error) {
      setResumeStatus(error.message);
    } finally {
      setIsUploadingResume(false);
    }
  };

  return (
    <div className="app-shell">
      <div className="top-stripe" aria-hidden="true"><span /><span /><span /></div>
      {/* Navbar */}
      <nav className="site-header page-width">
        <a className="brand" href="#home" aria-label="Job AI Assistant home">
          <span className="brand-mark"><BriefcaseBusiness size={19} /></span>
          <span className="brand-copy"><strong>Job AI Assistant</strong><small>CAREER WORKSPACE</small></span>
        </a>

        <div className="header-actions">
          <span className="secure-label"><span className="status-dot" />{isLoggedIn ? "Workspace active" : "Your next move starts here"}</span>
          <div className="account-menu" ref={accountMenuRef}>
          <div
            id="google-signin-button"
            className="google-button-wrap"
            style={{ display: isLoggedIn ? "none" : "flex" }}
          ></div>

          {isLoggedIn && (
            <>
              <button
                onClick={() => setDropdownOpen(!dropdownOpen)}
                className="account-trigger"
                aria-expanded={dropdownOpen}
                aria-haspopup="menu"
              >
                <span className="avatar-mark">{user?.name?.charAt(0)?.toUpperCase() || "U"}</span>
                <span className="account-name">{user?.name || "User"}</span>
                <ChevronDown size={16} />
              </button>

              {dropdownOpen && (
                <div className="account-dropdown" role="menu">
                  <button role="menuitem" onClick={() => setDropdownOpen(false)}>
                    Profile
                  </button>
                  <button role="menuitem" onClick={() => setDropdownOpen(false)}>
                    Settings
                  </button>
                  <button
                    role="menuitem"
                    onClick={() => {
                      fetch(`${API_BASE_URL}/auth/logout`, {
                        method: "POST",
                        credentials: "include",
                      }).catch((error) => console.error("Logout request failed", error));
                      setIsLoggedIn(false);
                      setUser(null);
                      setDropdownOpen(false);
                      localStorage.removeItem("jwtToken");
                      localStorage.removeItem("user");
                      setResumeFile(null);
                      setResumeFileName("");
                      setResumeStatus("");
                    }}
                  >
                    Sign out
                  </button>
                </div>
              )}
            </>
          )}
          </div>
        </div>
      </nav>

      {/* Hero Section */}
      <main id="home" className="page-width main-content">
        <section className="hero-section">
          <div className="hero-copy">
            <p className="eyebrow"><Sparkles size={14} /> YOUR CAREER, IN MOTION</p>
            <h1>
              {isLoggedIn ? <>Welcome back,<br /><span>{user?.name?.split(" ")[0] || "job seeker"}.</span></> : <>Make your next move<br /><span>count.</span></>}
            </h1>
            <p className="hero-description">A clearer, more confident job search starts with the story your resume tells.</p>
            <div className="benefit-line" aria-live="polite">
              <span className="benefit-indicator" />
              <span>{banners[bannerIndex]}</span>
            </div>
          </div>
          <aside className="focus-panel">
            <span className="focus-kicker">A GOOD PLACE TO BEGIN</span>
            <span className="focus-number">01</span>
            <div className="focus-illustration" aria-hidden="true">
              <div className="doc-sheet"><span /><span /><span /><i /></div>
              <span className="sparkle-mark"><Sparkles size={18} /></span>
            </div>
            <h2>Your experience<br />deserves a spotlight.</h2>
            <div className="focus-panel-bottom"><span>THE FIRST STEP</span><span><FileText size={14} /> Resume</span></div>
          </aside>
        </section>

        <section className="workspace-section">
          <div className="section-heading">
            <div><p className="eyebrow">YOUR WORKSPACE</p><h2>{isLoggedIn ? "Your resume" : "Start with your story"}</h2></div>
            <span className="file-limit"><span className="status-dot" /> PRIVATE & SECURE</span>
          </div>

        {isLoggedIn && (
          <form onSubmit={handleResumeUpload} className="resume-workspace">
            <div className="resume-intro">
              <span className="resume-icon"><FileText size={22} /></span>
              <div>
                <h3>{resumeFileName ? "Resume on file" : "Add your resume"}</h3>
                <p>{resumeFileName || "Keep your latest experience ready for your next opportunity."}</p>
              </div>
            </div>
            <label className={`upload-zone${resumeFile ? " has-file" : ""}`} htmlFor="resume-upload">
              <input
                id="resume-upload"
                type="file"
                accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                onChange={(event) => setResumeFile(event.target.files?.[0] || null)}
              />
              <span className="upload-icon"><Upload size={19} /></span>
              <span className="upload-copy"><strong>{resumeFile ? resumeFile.name : "Choose a file to upload"}</strong><small>PDF or DOCX · up to 10 MB</small></span>
              <span className="browse-action">Browse files</span>
            </label>
            <div className="upload-footer">
              <p role="status" className="upload-status">{resumeStatus || "Your resume is only visible to you."}</p>
              <button className="upload-submit" type="submit" disabled={isUploadingResume || !resumeFile}>
                <Upload size={16} /> {isUploadingResume ? "Uploading..." : resumeFileName ? "Replace resume" : "Upload resume"}
              </button>
            </div>
          </form>
        )}

        {!isLoggedIn && (
          <div className="resume-workspace sign-in-state">
            <span className="resume-icon"><FileText size={22} /></span>
            <div><h3>Your resume workspace is ready</h3><p>Sign in with Google to upload and keep your resume with your account.</p></div>
          </div>
        )}

        {/* Orchestrator Test Button */}
        <div className="service-row">
          <div className="service-copy"><span className="service-mark"><span /></span><div><strong>Connection check</strong><p>Orchestrator service status</p></div></div>
          <button
            onClick={async () => {
              try {
                const response = await fetch("http://localhost:8080/api/orchestrator/health");
                const data = await response.json();
                alert(`Status: ${data.status}\nTime: ${data.timestamp}`);
              } catch {
                alert("Failed to connect to Orchestrator Service");
              }
            }}
            className="service-button"
          >
            Test connection <span aria-hidden="true">↗</span>
          </button>
        </div>
        </section>
      </main>

      {/* Footer */}
      <footer className="site-footer page-width">
        <span>© {new Date().getFullYear()} Job AI Assistant</span>
        <span>Made for what comes next <b>✳</b></span>
      </footer>
    </div>
  );
}