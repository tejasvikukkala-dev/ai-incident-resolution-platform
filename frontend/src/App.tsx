import { useState, Suspense, lazy } from "react";
import {
  NavLink,
  Routes,
  Route,
  Navigate,
  useLocation,
} from "react-router-dom";
import {
  Box,
  Drawer,
  List,
  ListItemButton,
  ListItemText,
  Typography,
  AppBar,
  Toolbar,
  IconButton,
  Button,
  Chip,
} from "@mui/material";
import MenuIcon from "@mui/icons-material/Menu";
import { useAuth } from "./auth";
import Login from "./pages/Login";
const Dashboard = lazy(() => import("./pages/Dashboard"));
const Incidents = lazy(() => import("./pages/Incidents"));
const IncidentDetails = lazy(() => import("./pages/IncidentDetails"));
const Approvals = lazy(() => import("./pages/Approvals"));
const Runbooks = lazy(() => import("./pages/Runbooks"));
const Audit = lazy(() => import("./pages/Audit"));
const Assistant = lazy(() => import("./pages/Assistant"));
const Health = lazy(() => import("./pages/Health"));
const nav = [
  ["/", "Dashboard"],
  ["/incidents/active", "Active Incidents"],
  ["/incidents", "All Incidents"],
  ["/approvals", "Approvals"],
  ["/runbooks", "Runbooks"],
  ["/audit", "Audit"],
  ["/assistant", "AI Assistant"],
  ["/health", "System Health"],
];
export default function App() {
  const { session, signOut } = useAuth(),
    [open, setOpen] = useState(false),
    loc = useLocation();
  if (!session) return <Login />;
  const sidebar = (
    <>
      <Box p={3}>
        <Typography
          variant="overline"
          sx={{ color: "#8eabc7", letterSpacing: 2 }}
        >
          OPERATIONS
        </Typography>
        <Typography variant="h6" color="white">
          Incident Resolution
        </Typography>
        <Typography variant="caption" sx={{ color: "#9aafc1" }}>
          Intelligence & response
        </Typography>
      </Box>
      <List sx={{ px: 1.5 }}>
        {nav.map(([to, label]) => (
          <ListItemButton
            component={NavLink}
            key={to}
            to={to}
            selected={loc.pathname === to}
            onClick={() => setOpen(false)}
            sx={{
              borderRadius: 1,
              mb: 0.5,
              color: "#b9c9d7",
              "&.Mui-selected": { bgcolor: "#28445f", color: "white" },
            }}
          >
            <ListItemText primary={label} />
          </ListItemButton>
        ))}
      </List>
      <Box p={3}>
        <Chip
          label={import.meta.env.VITE_DEPLOYMENT_LABEL || "LOCAL DEVELOPMENT"}
          size="small"
          sx={{ color: "#8fc9bc", bgcolor: "#173d3d" }}
        />
        <Typography variant="caption" display="block" mt={2} color="#9aafc1">
          Human-approved decisions.
          <br />
          Policy-controlled execution.
        </Typography>
      </Box>
    </>
  );
  return (
    <Box sx={{ display: "flex", minHeight: "100vh" }}>
      <Box component="nav" sx={{ width: { md: 244 }, flexShrink: 0 }}>
        <Drawer
          variant="permanent"
          sx={{
            display: { xs: "none", md: "block" },
            "& .MuiDrawer-paper": { width: 244, bgcolor: "#13283c", border: 0 },
          }}
        >
          {sidebar}
        </Drawer>
        <Drawer
          open={open}
          onClose={() => setOpen(false)}
          sx={{ "& .MuiDrawer-paper": { width: 244, bgcolor: "#13283c" } }}
        >
          {sidebar}
        </Drawer>
      </Box>
      <Box sx={{ flex: 1, minWidth: 0 }}>
        <AppBar
          position="sticky"
          color="inherit"
          elevation={0}
          sx={{ borderBottom: "1px solid #dce3e9" }}
        >
          <Toolbar>
            <IconButton
              aria-label="Open navigation"
              sx={{ display: { md: "none" }, mr: 1 }}
              onClick={() => setOpen(true)}
            >
              <MenuIcon />
            </IconButton>
            <Typography variant="subtitle2" sx={{ flex: 1 }}>
              Operations workspace
            </Typography>
            <Typography variant="body2" color="text.secondary" mr={2}>
              {session.username}
            </Typography>
            <Button onClick={signOut}>Sign out</Button>
          </Toolbar>
        </AppBar>
        <Box
          component="main"
          sx={{ p: { xs: 2, lg: 4 }, maxWidth: 1800, mx: "auto" }}
        >
          <Suspense
            fallback={<Typography role="status">Loading page…</Typography>}
          >
            <Routes>
              <Route path="/" element={<Dashboard />} />
              <Route path="/incidents/active" element={<Incidents active />} />
              <Route path="/incidents" element={<Incidents />} />
              <Route path="/incidents/:id" element={<IncidentDetails />} />
              <Route path="/approvals" element={<Approvals />} />
              <Route path="/runbooks" element={<Runbooks />} />
              <Route path="/audit" element={<Audit />} />
              <Route path="/assistant" element={<Assistant />} />
              <Route path="/health" element={<Health />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </Suspense>
        </Box>
      </Box>
    </Box>
  );
}
