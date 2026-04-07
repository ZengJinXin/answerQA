import axios from "axios";

const baseURL = import.meta.env.VITE_API_BASE || "";

export const http = axios.create({
  baseURL,
  timeout: 120000,
  headers: { "Content-Type": "application/json" },
});

export interface Result<T> {
  code: number;
  message: string;
  data: T;
}
