const BASE_URL = "http://localhost:8080";

const api = axios.create({
  baseURL: BASE_URL
});

api.interceptors.request.use(config => {
  const token = localStorage.getItem("jwtToken");
  if (token) config.headers["Authorization"] = "Bearer " + token;
  return config;
});

let selectedFile = null;
let allFiles = [];
let uploadMode = "normal";

/* ================= LOGIN ================= */

async function handleLogin() {
  const username = document.getElementById("username").value.trim();
  const password = document.getElementById("password").value;

  try {
    const res = await axios.post(`${BASE_URL}/auth/login`, {
  username,
  password
});

    localStorage.setItem("jwtToken", res.data);
    localStorage.setItem("username", username);

    window.location.href = "dashboard.html";
  } catch {
    alert("Login failed");
  }
}

/* ================= INIT ================= */

window.onload = () => {
  if (document.getElementById("filesSection")) {
    if (!localStorage.getItem("jwtToken")) {
      window.location.href = "index.html";
      return;
    }
    document.getElementById("navUsername").textContent =
      localStorage.getItem("username");
    loadFiles();
  }
};

function logout() {
  localStorage.clear();
  window.location.href = "index.html";
}

/* ================= FILES ================= */

async function loadFiles() {
  const tbody = document.getElementById("filesTableBody");

  try {
    const res = await api.get("/files");
    allFiles = res.data;

    if (allFiles.length === 0) {
      tbody.innerHTML = `<tr><td colspan="5">No files</td></tr>`;
      return;
    }

    tbody.innerHTML = allFiles
      .map(
        (f, i) => `
<tr>
  <td>${i + 1}</td>
  <td>${f.fileName}</td>
  <td>-</td>
  <td>${f.uploadTime || "-"}</td>
  <td class="action-cell">

    <button onclick="openFile('${f.fileName}')" class="btn-action">
      <i class="bi bi-eye"></i>
    </button>

    <button onclick="downloadFile('${f.fileName}')" class="btn-action">
      <i class="bi bi-download"></i>
    </button>

    <button onclick="deleteFile(${f.id})" class="btn-action danger">
      <i class="bi bi-trash"></i>
    </button>

    <button onclick="triggerUpdate(${f.id})" class="btn-action">
      <i class="bi bi-arrow-repeat"></i>
    </button>

    <button onclick="openShare('${f.fileName}')" class="btn-action">
      <i class="bi bi-share"></i>
    </button>

  </td>
</tr>
`
      )
      .join("");

    populateFileDropdowns();

  } catch {
    tbody.innerHTML = `<tr><td colspan="5">Error loading</td></tr>`;
  }
}

/* ================= DOWNLOAD ================= */

async function downloadFile(fileName) {
  try {
    const res = await api.get(`/files/download/${fileName}`, {
      responseType: "blob"
    });

    const url = window.URL.createObjectURL(new Blob([res.data]));
    const a = document.createElement("a");
    a.href = url;
    a.download = fileName;
    a.click();
  } catch {
    alert("Download failed");
  }
}

/* ================= DELETE ================= */

async function deleteFile(fileId) {
  if (!confirm("Delete this file?")) return;

  try {
    await api.delete(`/files/delete/${fileId}`);
    alert("Deleted");
    loadFiles();
  } catch (err) {
    console.log(err);
    alert("Delete failed");
  }
}
/* ================= UPDATE ================= */

function triggerUpdate(fileId) {
  const input = document.createElement("input");
  input.type = "file";

  input.onchange = async () => {
    const file = input.files[0];
    if (!file) return;

    const form = new FormData();
    form.append("file", file);

    try {
      await api.put(`/files/update/${fileId}`, form);
      alert("File updated successfully!");
      loadFiles();
    } catch (err) {
      alert("Update failed");
    }
  };

  input.click();
}

/* ================= UPLOAD ================= */

function setUploadMode(mode) {
  uploadMode = mode;

  const normalBtn = document.getElementById("btnNormal");
  const chunkBtn  = document.getElementById("btnChunk");
  const chunkBox  = document.getElementById("chunkOptions");

  if (mode === "normal") {
    normalBtn.classList.add("active");
    chunkBtn.classList.remove("active");
    if (chunkBox) chunkBox.style.display = "none";
  } else {
    chunkBtn.classList.add("active");
    normalBtn.classList.remove("active");
    if (chunkBox) chunkBox.style.display = "block";
  }
}

function onFileSelected(input) {
  selectedFile = input.files[0];
}

async function uploadFile() {
  if (!selectedFile) return alert("Select file");

  if (uploadMode === "normal") uploadNormal();
  else uploadChunk();
}

async function uploadNormal() {
  const form = new FormData();
  form.append("file", selectedFile);

  try {
    await api.post("/files/upload", form);
    alert("Uploaded");
    loadFiles();
  } catch {
    alert("Upload failed");
  }
}

/* ================= CHUNK UPLOAD ================= */

async function uploadChunk() {
  const chunkSize = 1024 * 1024;
  const totalChunks = Math.ceil(selectedFile.size / chunkSize);

  for (let i = 0; i < totalChunks; i++) {
    const chunk = selectedFile.slice(i * chunkSize, (i + 1) * chunkSize);

    const form = new FormData();
    form.append("file", chunk);
    form.append("fileName", selectedFile.name);
    form.append("chunkIndex", i);
    form.append("totalChunks", totalChunks);

    await api.post("/files/upload-chunk", form);
  }

  alert("Chunk upload complete");
  loadFiles();
}

/* ================= SHARE ================= */

async function shareFile() {
  const fileName = document.getElementById("shareFileSelect").value;
  const email = document.getElementById("shareEmail").value;
  const permission = document
  .querySelector("input[name='permission']:checked")
  .value
  .toUpperCase();

  try {
    await api.post(
      `/files/share?fileName=${fileName}&email=${email}&permissions=${permission}`
    );
    alert("Shared");
  } catch {
    alert("Share failed");
  }
}

/* ================= PUBLIC LINK ================= */

async function generatePublicLink() {
  const fileName = document.getElementById("publicLinkFileSelect").value;

  try {
    const res = await api.post(
      `/files/generate-link?fileName=${fileName}`
    );

    document.getElementById("publicLinkValue").value = res.data;
    document.getElementById("publicLinkResult").style.display = "block";
  } catch {
    alert("Failed");
  }
}

/* ================= DROPDOWNS ================= */

function populateFileDropdowns() {
  const options =
    `<option value="">Select</option>` +
    allFiles
      .map(f => `<option value="${f.fileName}">${f.fileName}</option>`)
      .join("");

  document.getElementById("shareFileSelect").innerHTML = options;
  document.getElementById("publicLinkFileSelect").innerHTML = options;
}

async function unshareFile() {
  const fileName = document.getElementById("shareFileSelect").value;
  const email = document.getElementById("shareEmail").value;

  if (!fileName || !email) return alert("Fill details");

  try {
    await api.post(`/files/unshare?fileName=${fileName}&email=${email}`);
    alert("Access removed");
  } catch {
    alert("Unshare failed");
  }
}

async function openFile(fileName) {
  try {
    const res = await api.get(`/files/download/${fileName}`, {
      responseType: "blob"
    });

    const url = window.URL.createObjectURL(new Blob([res.data]));
    window.open(url, "_blank");

  } catch (error) {
    alert("Open failed");
  }
}

async function handleRegister() {
  const username = document.getElementById("regUsername").value.trim();
  const email    = document.getElementById("regEmail").value.trim();
  const password = document.getElementById("regPassword").value;

  try {
    const res = await axios.post('http://localhost:8080/auth/register', {
      username, email, password
    });
    alert('Registration successful!');
    window.location.href = 'index.html'; // redirect to login
  } catch (err) {
    alert('Registration failed: ' + (err.response?.data?.message || err.message));
  }
}

/* ── UTILITIES ── */

function goToStep2() {
  document.getElementById("formStep1").style.display = "none";
  document.getElementById("formStep2").style.display = "block";
}

function checkUsername() {
  console.log("Checking username...");
}
function checkPasswordStrength() {
  // temporary stub
}

function checkPasswordMatch() {
  // temporary stub
}

function showToast(message, type = "info") {
  const toast = document.getElementById("toast");
  if (!toast) return;
  const icons = { success: "bi-check-circle-fill", error: "bi-x-circle-fill", info: "bi-info-circle-fill" };
  const colors = { success: "var(--green)", error: "var(--red)", info: "var(--blue)" };
  toast.className = `toast-custom ${type}`;
  toast.innerHTML = `<i class="bi ${icons[type]}" style="color:${colors[type]}"></i> ${message}`;
  toast.style.display = "flex";
  clearTimeout(toast._timer);
  toast._timer = setTimeout(() => { toast.style.display = "none"; }, 3500);
}

function handleApiError(error, fallbackMsg) {
  if (error.response) {
    const msg = error.response.data?.message || error.response.statusText || fallbackMsg;
    showToast(`Error ${error.response.status}: ${msg}`, "error");
    if (error.response.status === 401 || error.response.status === 403) {
      setTimeout(() => { localStorage.removeItem("jwtToken"); window.location.href = "index.html"; }, 1500);
    }
  } else {
    showToast(fallbackMsg + ": Cannot reach backend at " + BASE_URL, "error");
  }
}

function formatFileSize(bytes) {
  if (!bytes || bytes === 0) return "0 B";
  const sizes = ["B", "KB", "MB", "GB"];
  const i = Math.floor(Math.log(bytes) / Math.log(1024));
  return (bytes / Math.pow(1024, i)).toFixed(1) + " " + sizes[i];
}

function formatDate(dateStr) {
  if (!dateStr) return "—";
  try { return new Date(dateStr).toLocaleDateString("en-IN", { day:"2-digit", month:"short", year:"numeric" }); }
  catch { return dateStr; }
}

function getFileIcon(name) {
  if (!name) return "bi-file-earmark";
  const ext = name.split(".").pop().toLowerCase();
  const map = { pdf:"bi-file-earmark-pdf", doc:"bi-file-earmark-word", docx:"bi-file-earmark-word", xls:"bi-file-earmark-excel", xlsx:"bi-file-earmark-excel", jpg:"bi-file-earmark-image", jpeg:"bi-file-earmark-image", png:"bi-file-earmark-image", zip:"bi-file-earmark-zip", rar:"bi-file-earmark-zip", mp4:"bi-file-earmark-play", mp3:"bi-file-earmark-music", txt:"bi-file-earmark-text", csv:"bi-file-earmark-spreadsheet", js:"bi-file-earmark-code", py:"bi-file-earmark-code", java:"bi-file-earmark-code" };
  return map[ext] || "bi-file-earmark";
}

function escHtml(str) {
  return String(str).replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;");
}

function showSection(sectionId) {
  // hide all sections
  document.querySelectorAll(".content-section").forEach(sec => {
    sec.style.display = "none";
  });


  // show selected section
  const active = document.getElementById(sectionId);
  if (active) active.style.display = "block";

  // OPTIONAL: highlight sidebar
  document.querySelectorAll(".sidebar-item").forEach(item => {
    item.classList.remove("active");
  });

  // highlight clicked tab (if ids exist)
  const tabMap = {
    uploadSection: "tab-upload",
    filesSection: "tab-files",
    shareSection: "tab-share",
    publicLinkSection: "tab-publiclink"
  };

  const tab = document.getElementById(tabMap[sectionId]);
  if (tab) tab.classList.add("active");

  // 🔥 IMPORTANT: populate dropdowns when needed
  if (sectionId === "shareSection" || sectionId === "publicLinkSection") {
    populateFileDropdowns();
  }
}