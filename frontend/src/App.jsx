import React, { useState, useEffect } from "react";
import { ChevronDown, Upload } from "lucide-react";

export default function LandingPage() {
  const [isLoggedIn, setIsLoggedIn] = useState(false);
  const [user, setUser] = useState(null);
  const [dropdownOpen, setDropdownOpen] = useState(false);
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
        const res = await fetch("http://localhost:8080/api/orchestrator/Auth/google", {
          method: "POST",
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
            const regRes = await fetch("http://localhost:8080/api/orchestrator/auth/register", {
              method: "POST",
              headers: {
                "Content-Type": "application/json",
              },
              body: JSON.stringify({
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
    if (!isLoggedIn) return;

    // Load the saved filename for the account represented by the access token.
    fetch("http://localhost:8080/api/orchestrator/resume", {
      headers: { Authorization: `Bearer ${localStorage.getItem("jwtToken")}` },
    })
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
      const response = await fetch("http://localhost:8080/api/orchestrator/resume", {
        method: "POST",
        headers: { Authorization: `Bearer ${localStorage.getItem("jwtToken")}` },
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
    <div className="min-h-screen bg-gray-200 flex flex-col">
      {/* Navbar */}
      <nav className="w-full max-w-screen-xl mx-auto flex justify-between items-center px-4 sm:px-6 md:px-8 py-4 bg-[#C8A2C8] shadow-md">
        <h1 className="text-lg sm:text-xl md:text-2xl font-semibold text-gray-800">Job AI Assistant</h1>

        <div className="relative">
          <div
            id="google-signin-button"
            style={{ display: isLoggedIn ? "none" : "block" }}
          ></div>

          {isLoggedIn && (
            <>
              <button
                onClick={() => setDropdownOpen(!dropdownOpen)}
                className="flex items-center gap-2 bg-gray-700 text-white px-3 sm:px-4 py-2 rounded-xl text-sm sm:text-base"
              >
                {user?.name || 'User'}
                <ChevronDown size={16} />
              </button>

              {dropdownOpen && (
                <div className="absolute right-0 mt-2 w-32 sm:w-40 bg-white rounded-xl shadow-lg">
                  <button className="block w-full text-left px-3 sm:px-4 py-2 hover:bg-gray-100 text-sm sm:text-base">
                    Profile
                  </button>
                  <button className="block w-full text-left px-3 sm:px-4 py-2 hover:bg-gray-100 text-sm sm:text-base">
                    Settings
                  </button>
                  <button
                    onClick={() => {
                      setIsLoggedIn(false);
                      setUser(null);
                      setDropdownOpen(false);
                      localStorage.removeItem("jwtToken");
                      localStorage.removeItem("user");
                      setResumeFile(null);
                      setResumeFileName("");
                      setResumeStatus("");
                    }}
                    className="block w-full text-left px-3 sm:px-4 py-2 hover:bg-gray-100 text-sm sm:text-base"
                  >
                    Logout
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      </nav>

      {/* Hero Section */}
      <div className="flex flex-1 flex-col items-center justify-center text-center px-4 sm:px-6 md:px-8 w-full max-w-screen-xl mx-auto">
        <h2 className="text-3xl sm:text-4xl md:text-5xl lg:text-6xl font-bold text-gray-800 mb-6">
          Power up your application process with AI
        </h2>

        <div className="bg-[#C8A2C8] text-gray-900 px-6 sm:px-8 py-3 sm:py-4 rounded-2xl shadow-xl text-lg sm:text-xl font-medium transition-all duration-500 max-w-xs sm:max-w-md md:max-w-lg">
          {banners[bannerIndex]}
        </div>

        {isLoggedIn && (
          <form onSubmit={handleResumeUpload} className="mt-8 w-full max-w-md text-left">
            <label htmlFor="resume-upload" className="mb-2 block font-medium text-gray-800">
              {resumeFileName ? `Current resume: ${resumeFileName}` : "Upload your resume"}
            </label>
            <div className="flex flex-col gap-3 sm:flex-row">
              <input
                id="resume-upload"
                type="file"
                accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                onChange={(event) => setResumeFile(event.target.files?.[0] || null)}
                className="min-w-0 flex-1 rounded border border-gray-400 bg-white p-2 text-sm text-gray-800"
              />
              <button
                type="submit"
                disabled={isUploadingResume}
                className="inline-flex items-center justify-center gap-2 rounded bg-gray-800 px-4 py-2 text-white hover:bg-gray-900 disabled:cursor-not-allowed disabled:opacity-60"
              >
                <Upload size={16} />
                {isUploadingResume ? "Uploading..." : "Upload"}
              </button>
            </div>
            <p className="mt-2 text-sm text-gray-600">PDF or DOCX, up to 10 MB.</p>
            {resumeStatus && <p role="status" className="mt-2 text-sm text-gray-800">{resumeStatus}</p>}
          </form>
        )}

        {/* Orchestrator Test Button */}
        <div className="mt-8 sm:mt-10">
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
            className="bg-gray-800 text-white px-4 sm:px-6 py-2 sm:py-3 rounded-2xl hover:bg-gray-900 transition shadow-lg text-sm sm:text-base"
          >
            Test Orchestrator API
          </button>
        </div>
      </div>

      {/* Footer */}
      <footer className="w-full max-w-screen-xl mx-auto bg-[#C8A2C8] text-center py-3 sm:py-4 text-gray-800 text-sm sm:text-base">
        © {new Date().getFullYear()} Job AI Assistant
      </footer>
    </div>
  );
}