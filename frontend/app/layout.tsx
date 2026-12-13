import "@fontsource-variable/inter";
import "./theme.css";
export const metadata = {
  title: "AEGIS • Operations",
  description: "Virtual transaction and risk management",
};
export default function Layout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
